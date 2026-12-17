package com.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 附件实体，对应 t_attachment
 */
@Data
@TableName("t_attachment")
public class Attachment implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** bill / reimbursement */
    private String businessType;

    private Long businessId;

    private String fileName;

    private String fileUrl;

    private Long fileSize;

    private String contentType;

    private LocalDateTime createTime;
}
