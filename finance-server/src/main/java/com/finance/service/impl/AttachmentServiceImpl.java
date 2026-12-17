package com.finance.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.finance.common.exception.BusinessException;
import com.finance.common.result.ResultCode;
import com.finance.config.MinioProperties;
import com.finance.config.PresignUrlBuilder;
import com.finance.entity.Attachment;
import com.finance.entity.Bill;
import com.finance.entity.Reimbursement;
import com.finance.entity.Role;
import com.finance.entity.User;
import com.finance.mapper.AttachmentMapper;
import com.finance.mapper.BillMapper;
import com.finance.mapper.ReimbursementMapper;
import com.finance.mapper.RoleMapper;
import com.finance.mapper.UserMapper;
import com.finance.service.AttachmentService;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 票据附件服务实现
 * <p>
 * 安全要点（对应任务书"票据存档 + 附件下载完整无误"）：
 * 1. 类型白名单：只看扩展名不够，同时校验 Content-Type，并禁止可执行文件；
 * 2. 大小上限 10MB，超限直接拒绝，不落盘；
 * 3. 对象名用 UUID 重写，杜绝同名覆盖与路径穿越；
 * 4. 私有桶 + 预签名临时地址，链接 10 分钟过期，不能长期外泄；
 * 5. 上传前校验业务单据真实存在且在权限范围内，避免"给别人的单子挂附件"。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AttachmentServiceImpl implements AttachmentService {

    /** 允许的扩展名 */
    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "pdf", "xlsx", "xls");

    /** 允许的 MIME */
    private static final Set<String> ALLOWED_CONTENT_TYPE = Set.of(
            "image/jpeg", "image/png", "application/pdf",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/octet-stream"  // 部分浏览器对 xlsx 会报 octet-stream，靠扩展名兜底
    );

    private static final long MAX_SIZE = 10L * 1024 * 1024;

    private final AttachmentMapper attachmentMapper;

    private final BillMapper billMapper;

    private final ReimbursementMapper reimbursementMapper;

    private final MinioClient minioClient;

    private final MinioProperties minioProperties;

    private final PresignUrlBuilder presignUrlBuilder;

    private final UserMapper userMapper;

    private final RoleMapper roleMapper;

    @Override
    public Attachment upload(MultipartFile file, String businessType, Long businessId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "请选择要上传的文件");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BusinessException(ResultCode.FILE_TOO_LARGE.getCode(),
                    "文件大小 " + file.getSize() / 1024 / 1024 + "MB，超过 10MB 限制");
        }
        checkBusinessAccess(businessType, businessId);

        String originalName = file.getOriginalFilename() == null ? "unnamed" : file.getOriginalFilename();
        String ext = extractExt(originalName);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_ALLOWED.getCode(),
                    "仅支持 jpg / jpeg / png / pdf / xlsx / xls，当前为 ." + ext);
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_CONTENT_TYPE.contains(contentType)) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_ALLOWED.getCode(),
                    "文件内容类型不被允许：" + contentType);
        }
        // 以真实字节判定的类型为准：浏览器/脚本常把图片声明成 octet-stream
        contentType = checkMagicNumber(file, ext);

        // 目录按 业务类型/年月 分片，避免单目录对象过多
        String objectName = businessType + "/" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"))
                + "/" + UUID.randomUUID().toString().replace("-", "") + "." + ext;

        try (InputStream in = file.getInputStream()) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(objectName)
                    .stream(in, file.getSize(), -1)
                    .contentType(contentType.isEmpty() ? "application/octet-stream" : contentType)
                    .build());
        } catch (Exception e) {
            log.error("附件上传 MinIO 失败: {}", e.getMessage(), e);
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAIL.getCode(), "文件上传失败，请稍后重试");
        }

        Attachment attachment = new Attachment();
        attachment.setBusinessType(businessType);
        attachment.setBusinessId(businessId);
        attachment.setFileName(originalName);
        attachment.setFileUrl(objectName);
        attachment.setFileSize(file.getSize());
        attachment.setContentType(contentType);
        attachmentMapper.insert(attachment);

        log.info("附件上传成功: id={}, business={}/{}, object={}",
                attachment.getId(), businessType, businessId, objectName);
        return attachment;
    }

    @Override
    public List<Attachment> listByBusiness(String businessType, Long businessId) {
        checkBusinessAccess(businessType, businessId);
        return attachmentMapper.selectList(new LambdaQueryWrapper<Attachment>()
                .eq(Attachment::getBusinessType, businessType)
                .eq(Attachment::getBusinessId, businessId)
                .orderByDesc(Attachment::getId));
    }

    @Override
    public Attachment getById(Long id) {
        return getExist(id);
    }

    @Override
    public String presignDownloadUrl(Long id) {
        Attachment attachment = getExist(id);
        checkBusinessAccess(attachment.getBusinessType(), attachment.getBusinessId());
        try {
            // 用对外地址签名，保证浏览器拿到的链接验签通过（不能先签再换 host）
            return presignUrlBuilder.build(
                    minioProperties.getBucket(),
                    attachment.getFileUrl(),
                    attachment.getFileName(),
                    minioProperties.getPresignExpireSeconds());
        } catch (Exception e) {
            log.error("生成预签名地址失败: {}", e.getMessage(), e);
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAIL.getCode(), "获取下载地址失败");
        }
    }

    @Override
    public byte[] download(Long id) {
        Attachment attachment = getExist(id);
        checkBusinessAccess(attachment.getBusinessType(), attachment.getBusinessId());
        try (InputStream in = minioClient.getObject(GetObjectArgs.builder()
                .bucket(minioProperties.getBucket())
                .object(attachment.getFileUrl())
                .build());
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            in.transferTo(out);
            return out.toByteArray();
        } catch (Exception e) {
            log.error("下载附件失败: {}", e.getMessage(), e);
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAIL.getCode(), "文件下载失败");
        }
    }

    @Override
    public void delete(Long id) {
        Attachment attachment = getExist(id);
        checkBusinessAccess(attachment.getBusinessType(), attachment.getBusinessId());
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(attachment.getFileUrl())
                    .build());
        } catch (Exception e) {
            // 对象已不存在也允许删记录，避免脏数据卡住用户
            log.warn("删除 MinIO 对象失败（继续删记录）: {}", e.getMessage());
        }
        attachmentMapper.deleteById(id);
    }

    private Attachment getExist(Long id) {
        Attachment attachment = attachmentMapper.selectById(id);
        if (attachment == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "附件不存在或已删除");
        }
        return attachment;
    }

    /**
     * 校验附件所属业务单据存在，并校验当前用户对这张单据有访问权。
     * <p>
     * 数据范围=「仅本人」时，只允许操作自己名下的账单/报销单，
     * 换一个 businessId 直接查别人的票据会被拒绝，杜绝 ID 遍历越权。
     */
    private void checkBusinessAccess(String businessType, Long businessId) {
        Long ownerId;
        if ("bill".equals(businessType)) {
            Bill bill = billMapper.selectById(businessId);
            if (bill == null) {
                throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "账单不存在，无法上传票据");
            }
            ownerId = bill.getUserId();
        } else if ("reimbursement".equals(businessType)) {
            Reimbursement reimb = reimbursementMapper.selectById(businessId);
            if (reimb == null) {
                throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "报销单不存在，无法上传票据");
            }
            ownerId = reimb.getUserId();
        } else {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    "businessType 仅支持 bill / reimbursement");
        }

        if (currentDataScope() == 1) {
            Long current = StpUtil.getLoginIdAsLong();
            if (ownerId == null || !ownerId.equals(current)) {
                throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "无权访问该单据的票据");
            }
        }
    }

    /**
     * 当前用户数据权限范围：1 仅本人，2/3 可跨用户
     */
    private Integer currentDataScope() {
        User user = userMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null || user.getRoleId() == null) {
            return 1;
        }
        Role role = roleMapper.selectById(user.getRoleId());
        return role == null || role.getDataScope() == null ? 1 : role.getDataScope();
    }

    /**
     * 判断 zip 里是否带 xlsx 的骨架文件 [Content_Types].xml。
     * zip 的本地文件头里文件名是明文，直接扫字节即可，不必解压。
     */
    private boolean looksLikeXlsx(MultipartFile file) {
        byte[] marker = "[Content_Types].xml".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        try (InputStream in = file.getInputStream()) {
            byte[] buf = in.readNBytes(64 * 1024);
            outer:
            for (int i = 0; i + marker.length <= buf.length; i++) {
                for (int j = 0; j < marker.length; j++) {
                    if (buf[i + j] != marker[j]) {
                        continue outer;
                    }
                }
                return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 文件头魔数校验：扩展名和 Content-Type 都由客户端说了算，必须再看真实字节，
     * 防止把可执行文件改名成 .png 传上来。
     * <p>
     * 判定依据是「真实内容属于允许的类型」，而不是「真实内容必须和扩展名一致」：
     * 客户端存在把 JPEG 图片存成 .png 的正常情况（截图工具、手机导出都会这样），
     * 卡扩展名一致会误伤真实票据，卡内容类型才是防伪装的关键。
     */
    private String checkMagicNumber(MultipartFile file, String ext) {
        byte[] head = new byte[8];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(head, 0, 8);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.FILE_UPLOAD_FAIL.getCode(), "文件读取失败");
        }
        if (read < 4) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_ALLOWED.getCode(), "文件内容为空或损坏");
        }

        boolean isJpeg = (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8 && (head[2] & 0xFF) == 0xFF;
        boolean isPng = (head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G';
        boolean isPdf = head[0] == '%' && head[1] == 'P' && head[2] == 'D' && head[3] == 'F';
        // xlsx 本质是 zip，但 zip 头只有 2 字节 PK，随手改个后缀的压缩包也能过；
        // 所以再要求它是 PK\x03\x04 且里面确实有 xlsx 必备的 [Content_Types].xml
        boolean isZip = (head[0] & 0xFF) == 0x50 && (head[1] & 0xFF) == 0x4B
                && (head[2] & 0xFF) == 0x03 && (head[3] & 0xFF) == 0x04;
        boolean isOle = (head[0] & 0xFF) == 0xD0 && (head[1] & 0xFF) == 0xCF
                && (head[2] & 0xFF) == 0x11 && (head[3] & 0xFF) == 0xE0;

        boolean imageExt = "jpg".equals(ext) || "jpeg".equals(ext) || "png".equals(ext);
        boolean excelExt = "xlsx".equals(ext) || "xls".equals(ext);

        boolean ok;
        if (imageExt) {
            ok = isJpeg || isPng;
        } else if ("pdf".equals(ext)) {
            ok = isPdf;
        } else if (excelExt) {
            ok = isOle || (isZip && looksLikeXlsx(file));
        } else {
            ok = false;
        }
        if (!ok) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_ALLOWED.getCode(),
                    "文件内容与所选格式不符，已拒绝上传");
        }
        // 回传按真实字节判定的类型：浏览器偶发把图片传成 octet-stream，
        // 若沿用客户端声明，前端就认不出这是图片、缩略图会空着
        if (isJpeg) {
            return "image/jpeg";
        }
        if (isPng) {
            return "image/png";
        }
        if (isPdf) {
            return "application/pdf";
        }
        return isOle ? "application/vnd.ms-excel"
                : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    }

    private String extractExt(String fileName) {
        int idx = fileName.lastIndexOf('.');
        if (idx < 0 || idx == fileName.length() - 1) {
            throw new BusinessException(ResultCode.FILE_TYPE_NOT_ALLOWED.getCode(), "文件缺少扩展名");
        }
        return fileName.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * 把预签名地址里的内网 endpoint 换成对外 endpoint
     */
    private String rewriteHost(String url) {
        String inner = trimSlash(minioProperties.getEndpoint());
        String outer = trimSlash(minioProperties.getPublicEndpoint());
        if (inner.equals(outer)) {
            return url;
        }
        return url.replace(inner, outer);
    }

    private String trimSlash(String s) {
        return s != null && s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
