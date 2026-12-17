package com.finance.service;

import com.finance.entity.Attachment;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 票据附件服务
 */
public interface AttachmentService {

    /**
     * 上传票据附件
     *
     * @param file         文件
     * @param businessType bill / reimbursement
     * @param businessId   业务单据 ID
     * @return 附件记录
     */
    Attachment upload(MultipartFile file, String businessType, Long businessId);

    /**
     * 查询单据的附件列表
     */
    List<Attachment> listByBusiness(String businessType, Long businessId);

    /**
     * 按 ID 查附件（不存在直接抛业务异常）
     */
    Attachment getById(Long id);

    /**
     * 生成一次性预签名下载地址（私有桶，不能直链）
     */
    String presignDownloadUrl(Long id);

    /**
     * 删除附件（同时删 MinIO 对象）
     */
    void delete(Long id);

    /**
     * 物理下载文件流，供后端中转下载使用
     */
    byte[] download(Long id);
}
