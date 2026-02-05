package com.example.POC.entity;// Report.java
import com.fasterxml.jackson.databind.JsonNode;         // Jackson
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;         // Hibernate 6+
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "report")
public class Report {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;

    @Column(unique = true)
    private Long reportId;

    private String reportStatus;
    private String agriStatus;
    private String mfiStatus;
    private String commercialStatus;

    // Tell Hibernate “this column is JSON”
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_json", columnDefinition = "jsonb")
    private JsonNode payloadJson;

    // getters/setters…

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public JsonNode getPayloadJson() {
        return payloadJson;
    }

    public void setPayloadJson(JsonNode payloadJson) {
        this.payloadJson = payloadJson;
    }

    public String getCommercialStatus() {
        return commercialStatus;
    }

    public void setCommercialStatus(String commercialStatus) {
        this.commercialStatus = commercialStatus;
    }

    public String getMfiStatus() {
        return mfiStatus;
    }

    public void setMfiStatus(String mfiStatus) {
        this.mfiStatus = mfiStatus;
    }

    public String getAgriStatus() {
        return agriStatus;
    }

    public void setAgriStatus(String agriStatus) {
        this.agriStatus = agriStatus;
    }

    public String getReportStatus() {
        return reportStatus;
    }

    public void setReportStatus(String reportStatus) {
        this.reportStatus = reportStatus;
    }

    public Long getReportId() {
        return reportId;
    }

    public void setReportId(Long reportId) {
        this.reportId = reportId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }
}
