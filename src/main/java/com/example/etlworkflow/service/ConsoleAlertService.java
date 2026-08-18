package com.example.etlworkflow.service;

import com.example.etlworkflow.entity.IncidentReport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ConsoleAlertService {

    private static final Logger log = LoggerFactory.getLogger(ConsoleAlertService.class);

    /**
     * Hàm giả lập gửi cảnh báo đỏ ra màn hình điều hành.
     * Có thể ném ra Exception (mô phỏng lỗi mạng, còi báo động hỏng...)
     */
    public void sendRedAlert(IncidentReport report, boolean simulateFailure) {
        log.info("Đang kết nối tới hệ thống phát thanh & còi báo động...");
        
        if (simulateFailure) {
            throw new RuntimeException("LỖI PHẦN CỨNG: Còi báo động không phản hồi hoặc nghẽn mạng!");
        }

        log.warn("================ CẢNH BÁO ĐỎ ==================");
        log.warn("KHẨN CẤP [{}]: Đơn hàng {} - Xe {}", 
                 report.getUrgency(), report.getOrderCode(), report.getLicensePlate());
        log.warn("Mô tả sự cố: {}", report.getIncidentType());
        log.warn("===============================================");
    }
}
