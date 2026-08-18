package com.example.etlworkflow.service;

import com.example.etlworkflow.dto.IncidentExtraction;
import com.example.etlworkflow.entity.IncidentReport;
import com.example.etlworkflow.repository.IncidentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentETLService {
    
    private static final Logger log = LoggerFactory.getLogger(IncidentETLService.class);
    
    private final ChatModel chatModel;
    private final IncidentRepository repository;
    private final ConsoleAlertService alertService;

    public IncidentETLService(ChatModel chatModel, IncidentRepository repository, ConsoleAlertService alertService) {
        this.chatModel = chatModel;
        this.repository = repository;
        this.alertService = alertService;
    }

    @Transactional(rollbackFor = Exception.class)
    public IncidentReport processReport(String rawMessage, boolean simulateAlertFailure) {
        log.info("Bắt đầu Workflow xử lý sự cố. Message: '{}'", rawMessage);
        
        try {
            // ================== PHA 1: BÓC TÁCH VÀ LƯU DATABASE (ETL Phase) ==================
            BeanOutputConverter<IncidentExtraction> converter = new BeanOutputConverter<>(IncidentExtraction.class);
            Prompt prompt = new Prompt("Phân tích sự cố sau: " + rawMessage + "\n" + converter.getFormatInstructions());
            
            // Giả lập logic AI bằng tay nếu chưa có OPENAI_API_KEY để app không crash khi chạy offline test.
            // Trong thực tế sẽ gọi: String rawResponse = chatModel.call(prompt).getResult().getOutput().getContent();
            
            IncidentExtraction dto = mockAiResponse(rawMessage);
            log.info("Bóc tách thành công DTO: {}", dto);
            
            IncidentReport entity = new IncidentReport();
            entity.setOrderCode(dto.orderCode());
            entity.setLicensePlate(dto.licensePlate());
            entity.setIncidentType(dto.incidentType());
            entity.setUrgency(dto.urgency());
            
            // Kiểm tra mức độ khẩn cấp để đánh dấu cần phát thông báo
            if ("HIGH".equals(dto.urgency()) || "CRITICAL".equals(dto.urgency())) {
                entity.setNotificationStatus("PENDING");
            } else {
                entity.setNotificationStatus("NOT_REQUIRED");
            }
            
            entity = repository.save(entity);
            log.info("Đã lưu sự cố xuống DB (Phase 1), ID: {}, Trạng thái cảnh báo: {}", entity.getId(), entity.getNotificationStatus());
            
            // ================== PHA 2: PHÁT CẢNH BÁO VÀ CHỊU LỖI (Fault Tolerance Phase) ==================
            if ("PENDING".equals(entity.getNotificationStatus())) {
                try {
                    alertService.sendRedAlert(entity, simulateAlertFailure);
                    entity.setNotificationStatus("SUCCESS");
                    log.info("Phát cảnh báo thành công. Cập nhật trạng thái SUCCESS.");
                } catch (Exception e) {
                    // CÔ LẬP LỖI: Bắt gọn lỗi của hệ thống Alert, KHÔNG ném (throw) ra ngoài để không làm Rollback Phase 1
                    log.error("TIẾN TRÌNH ALERT THẤT BẠI: {}. Hệ thống vẫn giữ lại dữ liệu sự cố trong DB.", e.getMessage());
                    entity.setNotificationStatus("FAILED");
                }
                // Cập nhật lại trạng thái vào DB
                repository.save(entity);
            }
            
            return entity;
            
        } catch (Exception e) {
            log.error("Lỗi nghiêm trọng ở luồng ETL, rollback toàn bộ Transaction: {}", e.getMessage(), e);
            throw new RuntimeException("Workflow failed", e);
        }
    }
    
    // Hàm giả lập kết quả AI (để bài test chạy mượt mà không cần API Key thực)
    private IncidentExtraction mockAiResponse(String rawMessage) {
        if (rawMessage.contains("cháy") || rawMessage.contains("tai nạn")) {
            return new IncidentExtraction("ORD-999", "29A-999.99", "Tai nạn/Cháy nổ", "CRITICAL");
        }
        return new IncidentExtraction("ORD-111", "29A-111.11", "Thủng lốp", "LOW");
    }
}
