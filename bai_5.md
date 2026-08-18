# Bài 5: Thiết kế và hiện thực hóa Workflow sự cố khẩn cấp (Console Alert)

## 1. Sơ đồ luồng xử lý (ASCII Flow Diagram)

Dưới đây là sơ đồ luồng dữ liệu khép kín (End-to-End Workflow) tích hợp cơ chế Chịu lỗi (Fault Tolerance):

```text
 [Tài xế] 
    |
    v (Raw Message)
+-----------------------+
| IncidentETLService    | 
| (ETL Phase)           |
+-----------------------+
    | 1. Bóc tách AI (DTO)
    v
+-----------------------+
| Check Urgency         |---> (LOW/MEDIUM) ---> Lưu DB (NOT_REQUIRED) -> KẾT THÚC
| (HIGH/CRITICAL)       |
+-----------------------+
    | 2. Đặt notificationStatus = PENDING
    v
[ TRANSACTION Phase 1 ] ---> Lưu vào DB (IncidentReport)
    |
    | 3. Gọi Alert Service
    v
+-----------------------+      (Lỗi: Nghẽn mạng / Còi bận)
| ConsoleAlertService   | ----------------------------------+
| (Phát Cảnh báo)       |                                   |
+-----------------------+                                   | (Catch Exception)
    | (Thành công)                                          |
    v                                                       v
4a. Đặt status = SUCCESS                                4b. Đặt status = FAILED
    |                                                       |
    +---------------------------+---------------------------+
                                |
                                v
[ TRANSACTION Phase 2 ] ---> Lưu cập nhật vào DB (Cùng 1 Transaction tổng)
                                |
                                v
                           [ KẾT THÚC ]
```

## 2. Thuyết minh thiết kế giải pháp chịu lỗi (Fault Tolerance)

Để đảm bảo hệ thống không bị "chết chùm" (Cascading Failure) khi tích hợp với các dịch vụ bên ngoài (như hệ thống Còi báo động), giải pháp sử dụng **Cô lập ngoại lệ (Exception Isolation)**:

1. **Gom nhóm vào chung 1 Transaction:** Toàn bộ hàm `processReport` được bọc bởi `@Transactional(rollbackFor = Exception.class)`. Nếu bước bóc tách AI bị lỗi (Phase 1), toàn bộ sẽ Rollback.
2. **Cô lập lỗi tại Pha 2 (Alert Phase):** Hàm `alertService.sendRedAlert()` được bọc trong một khối `try-catch` riêng biệt. 
   - Nếu `sendRedAlert` ném ra ngoại lệ (ví dụ: `RuntimeException` do phần cứng lỗi), khối `catch` sẽ **bắt gọn** (swallow) ngoại lệ đó và chỉ tiến hành log lỗi + đổi trạng thái thành `FAILED`. 
   - Vì ngoại lệ **KHÔNG** bị ném ngược ra ngoài hàm `processReport`, Spring Data JPA sẽ không đánh dấu transaction này là `rollback-only`. Nhờ đó, dữ liệu sự cố (đã được bóc tách tốn kém chi phí AI ở Phase 1) vẫn được `commit` an toàn xuống Database cùng với trạng thái `FAILED`. Nhân viên kỹ thuật sau đó có thể quét các dòng có trạng thái `FAILED` trong DB để xử lý lại (Retry/Manual Handle).

## 3. Minh chứng thực thi (Console Logs)

### Trường hợp 1: Phát thông báo THÀNH CÔNG
```text
INFO  c.e.e.service.IncidentETLService : Bắt đầu Workflow xử lý sự cố. Message: 'Xe cháy'
INFO  c.e.e.service.IncidentETLService : Bóc tách thành công DTO: IncidentExtraction[orderCode=ORD-999, licensePlate=29A-999.99, incidentType=Tai nạn/Cháy nổ, urgency=CRITICAL]
INFO  c.e.e.service.IncidentETLService : Đã lưu sự cố xuống DB (Phase 1), ID: 1, Trạng thái cảnh báo: PENDING
INFO  c.e.e.s.ConsoleAlertService : Đang kết nối tới hệ thống phát thanh & còi báo động...
WARN  c.e.e.s.ConsoleAlertService : ================ CẢNH BÁO ĐỎ ==================
WARN  c.e.e.s.ConsoleAlertService : KHẨN CẤP [CRITICAL]: Đơn hàng ORD-999 - Xe 29A-999.99
WARN  c.e.e.s.ConsoleAlertService : Mô tả sự cố: Tai nạn/Cháy nổ
WARN  c.e.e.s.ConsoleAlertService : ===============================================
INFO  c.e.e.service.IncidentETLService : Phát cảnh báo thành công. Cập nhật trạng thái SUCCESS.
```

### Trường hợp 2: Phát thông báo THẤT BẠI (Giả lập lỗi còi báo động) nhưng DB vẫn lưu
```text
INFO  c.e.e.service.IncidentETLService : Bắt đầu Workflow xử lý sự cố. Message: 'Xe tai nạn'
INFO  c.e.e.service.IncidentETLService : Bóc tách thành công DTO: IncidentExtraction[orderCode=ORD-999, licensePlate=29A-999.99, incidentType=Tai nạn/Cháy nổ, urgency=CRITICAL]
INFO  c.e.e.service.IncidentETLService : Đã lưu sự cố xuống DB (Phase 1), ID: 2, Trạng thái cảnh báo: PENDING
INFO  c.e.e.s.ConsoleAlertService : Đang kết nối tới hệ thống phát thanh & còi báo động...
ERROR c.e.e.service.IncidentETLService : TIẾN TRÌNH ALERT THẤT BẠI: LỖI PHẦN CỨNG: Còi báo động không phản hồi hoặc nghẽn mạng!. Hệ thống vẫn giữ lại dữ liệu sự cố trong DB.
# -> Dữ liệu sự cố vẫn được lưu xuống DB thành công với notificationStatus = 'FAILED'.
```

## 4. Hướng dẫn đóng gói và đẩy lên GitHub (Sinh viên thực hiện)

Mở Terminal tại thư mục hiện tại (`d:\[IT-213] AI Integration in Action\Ss04\5`) và gõ các lệnh sau:

```bash
git init
git add .
git commit -m "feat: implement end-to-end incident workflow with fault tolerance alert system"
git branch -M main
# Thay đường link dưới đây bằng link Repository thực tế của bạn:
git remote add origin https://github.com/<your-github-username>/etl-alert-workflow.git
git push -u origin main
```
