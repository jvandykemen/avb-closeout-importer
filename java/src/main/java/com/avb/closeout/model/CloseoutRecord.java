package com.avb.closeout.model;

public class CloseoutRecord {
    private String avbSku;
    private String closeoutId;
    private int linqId;
    private String avbStatus;
    private String closeoutType;
    private String avbBrand;

    public CloseoutRecord() {}

    public CloseoutRecord(String avbSku, String closeoutId, int linqId,
                          String avbStatus, String closeoutType, String avbBrand) {
        this.avbSku = avbSku;
        this.closeoutId = closeoutId;
        this.linqId = linqId;
        this.avbStatus = avbStatus;
        this.closeoutType = closeoutType;
        this.avbBrand = avbBrand;
    }

    public String getAvbSku() { return avbSku; }
    public void setAvbSku(String avbSku) { this.avbSku = avbSku; }

    public String getCloseoutId() { return closeoutId; }
    public void setCloseoutId(String closeoutId) { this.closeoutId = closeoutId; }

    public int getLinqId() { return linqId; }
    public void setLinqId(int linqId) { this.linqId = linqId; }

    public String getAvbStatus() { return avbStatus; }
    public void setAvbStatus(String avbStatus) { this.avbStatus = avbStatus; }

    public String getCloseoutType() { return closeoutType; }
    public void setCloseoutType(String closeoutType) { this.closeoutType = closeoutType; }

    public String getAvbBrand() { return avbBrand; }
    public void setAvbBrand(String avbBrand) { this.avbBrand = avbBrand; }
}
