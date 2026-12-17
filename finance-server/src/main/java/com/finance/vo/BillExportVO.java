package com.finance.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 账单导出对象（Excel 表头）
 */
@Data
public class BillExportVO implements Serializable {

    @ExcelProperty("单号")
    @ColumnWidth(24)
    private String billNo;

    @ExcelProperty("账套")
    @ColumnWidth(14)
    private String bookName;

    @ExcelProperty("分类")
    @ColumnWidth(12)
    private String categoryName;

    @ExcelProperty("收支类型")
    @ColumnWidth(10)
    private String typeName;

    @ExcelProperty("金额(元)")
    @ColumnWidth(14)
    private BigDecimal amount;

    @ExcelProperty("支付方式")
    @ColumnWidth(12)
    private String payType;

    @ExcelProperty("备注")
    @ColumnWidth(24)
    private String remark;

    @ExcelProperty("录入人")
    @ColumnWidth(14)
    private String userName;

    @ExcelProperty("收支时间")
    @ColumnWidth(20)
    private String billTime;
}
