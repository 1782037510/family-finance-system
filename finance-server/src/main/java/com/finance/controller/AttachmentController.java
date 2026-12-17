package com.finance.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.finance.common.annotation.OperationLog;
import com.finance.common.result.R;
import com.finance.entity.Attachment;
import com.finance.service.AttachmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 票据附件接口
 * <p>
 * 提供两种下载方式：
 * 1. 预签名地址 /url/{id}：前端下载直连 MinIO，不占后端带宽（默认走这个）；
 * 2. 后端中转 /download/{id}：MinIO 对外端口不可达时兜底，保证票据一定能取到。
 */
@Tag(name = "票据附件")
@RestController
@RequestMapping("/api/attachment")
@RequiredArgsConstructor
public class AttachmentController {

    private final AttachmentService attachmentService;

    @Operation(summary = "上传票据附件（jpg/png/pdf/xlsx，≤10MB）")
    @SaCheckPermission("attachment:upload")
    @OperationLog(businessType = "附件", operateType = "上传")
    @PostMapping("/upload")
    public R<Attachment> upload(
            @Parameter(description = "文件") @RequestParam("file") MultipartFile file,
            @Parameter(description = "业务类型 bill / reimbursement") @RequestParam String businessType,
            @Parameter(description = "业务单据 ID") @RequestParam Long businessId) {
        return R.ok("上传成功", attachmentService.upload(file, businessType, businessId));
    }

    @Operation(summary = "查询单据的附件列表")
    @SaCheckLogin
    @GetMapping("/list")
    public R<List<Attachment>> list(@RequestParam String businessType, @RequestParam Long businessId) {
        return R.ok(attachmentService.listByBusiness(businessType, businessId));
    }

    @Operation(summary = "获取预签名下载地址（默认 10 分钟有效）")
    @SaCheckLogin
    @GetMapping("/url/{id}")
    public R<String> url(@PathVariable Long id) {
        return R.ok(attachmentService.presignDownloadUrl(id));
    }

    @Operation(summary = "后端中转下载")
    @SaCheckLogin
    @GetMapping("/download/{id}")
    public void download(@PathVariable Long id, HttpServletResponse response) throws IOException {
        Attachment attachment = attachmentService.getById(id);
        byte[] bytes = attachmentService.download(id);

        response.setContentType(attachment.getContentType() == null
                ? "application/octet-stream" : attachment.getContentType());
        response.setCharacterEncoding("utf-8");
        response.setContentLength(bytes.length);
        // 下载时还原原始文件名，中文用 URL 编码，避免乱码
        String encoded = URLEncoder.encode(attachment.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename=" + encoded);
        response.setHeader("Access-Control-Expose-Headers", "Content-Disposition");
        response.getOutputStream().write(bytes);
    }

    @Operation(summary = "删除附件（同时删除存储对象）")
    @SaCheckPermission("attachment:delete")
    @OperationLog(businessType = "附件", operateType = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        attachmentService.delete(id);
        return R.ok();
    }
}
