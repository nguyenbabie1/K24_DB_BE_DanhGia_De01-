# Bài làm CinemaBox – Database + Backend

Họ tên:Đoàn Trung Nguyên
Mã sinh viên:PTIT-HN-015
Lớp:HN-K24-CNTT4

## Pha 1 (không dùng AI)

Tự đánh dấu phần đã xong trước mốc 1 (chỉ để GV tham khảo, không thay cho kết quả chấm):

- [ ] I1  - [ ] I2  - [ ] I3  - [ ] Endpoint GET /api/showtimes/{id}
- [ ] F1  - [ ] F2  - [ ] F3  - [ ] API khách hàng (tạo, xem, danh sách, validate, lỗi)

Ghi chú (nếu có):

## Pha 2 (được dùng AI)

### Cách bạn chống bán vượt số ghế khi nhiều người đặt cùng lúc

Sử dụng khóa bi quan (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) trên phương thức `findByIdForUpdate` trong `ShowtimeRepository` khi đọc bản ghi `Showtime` trong `@Transactional` của `BookingService.create`. Nhờ đó các giao dịch đặt cùng suất chiếu phải xếp hàng tuần tự cho tới khi giao dịch trước commit hoặc rollback, tránh đọc cùng một giá trị `available_seats` cũ. Đã kiểm chứng bằng test đồng thời `BookingFlowTest.datVeDongThoiKhongBanVuotSoGhe` (10 luồng cùng đặt 1 ghế trên suất chiếu có 5 ghế: đúng 5 thành công, 5 trả 409 CONFLICT, `available_seats` về 0).

### Cách bạn hoàn tác khi thanh toán lỗi

Toàn bộ phương thức `BookingService.create` được bọc trong `@Transactional`, thực hiện kiểm tra và trừ `availableSeats` trước khi gọi `PaymentGateway.charge(...)`. Khi cổng thanh toán ném `PaymentFailedException` (là `RuntimeException`, ví dụ khi tổng tiền vượt `1.000.000` đồng), Spring tự động rollback transaction nên `available_seats` giữ nguyên và không có bản ghi `Booking` nào được lưu; đồng thời `GlobalExceptionHandler` bắt `PaymentFailedException` trả về HTTP `402` (`PAYMENT_FAILED`). Đã kiểm chứng bằng test `BookingFlowTest.thanhToanLoiHoanTacSoGhe`.

### Test bạn đã viết (tên lớp, tên test, mỗi test kiểm tra điều gì)

Lớp `vn.rikkei.cinemabox.BookingFlowTest`:
- `datVeThanhCongGiamGiaGoldVaTruGhe`: kiểm tra `POST /api/bookings` cho khách `GOLD` được giảm 10%, trả HTTP 201 với `status = CONFIRMED`, có `paymentRef`, và `availableSeats` giảm đúng số lượng đặt.
- `thanhToanLoiHoanTacSoGhe`: kiểm tra khi tổng tiền vượt hạn mức 1.000.000 đồng, API trả HTTP 402 (`PAYMENT_FAILED`), `availableSeats` được rollback giữ nguyên và số lượng `Booking` không tăng.
- `datVeDongThoiKhongBanVuotSoGhe`: dùng `ExecutorService` và `CountDownLatch` bắn đồng thời 10 request đặt 1 ghế vào suất chiếu còn 5 ghế; kiểm tra đúng 5 request trả 201, 5 request trả 409 (`INSUFFICIENT_SEATS`) và `availableSeats` còn 0.

### Nhật ký dùng AI

| # | Bạn hỏi AI điều gì | AI gợi ý gì | Bạn giữ / sửa / bỏ, vì sao |
|---|---|---|---|
| 1 | Giải thích lỗi `existsByEmail(String)` undefined ở `CustomerRepository` | Khai báo `boolean existsByEmail(String email);` trong `CustomerRepository` theo chuẩn Spring Data JPA | Giữ nguyên, vì đúng cơ chế derived query của Spring Data JPA và khớp field `email` của `Customer` |
| 2 | Đề xuất và triển khai luồng đặt vé Pha 2 (chống bán vượt ghế, rollback khi thanh toán lỗi) | Dùng `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên `ShowtimeRepository`, `@Transactional` trong `BookingService`, xử lý `InsufficientSeatsException` (409) và `PaymentFailedException` (402) trong `GlobalExceptionHandler` | Giữ cấu trúc chính và kiểm tra lại mức giảm giá 10% cho khách `GOLD` khớp với `data.sql` |
| 3 | Sinh test cho đặt vé, rollback và đồng thời | Tạo `BookingFlowTest` với 3 test (`datVeThanhCongGiamGiaGoldVaTruGhe`, `thanhToanLoiHoanTacSoGhe`, `datVeDongThoiKhongBanVuotSoGhe`) và chạy `mvn test` kiểm chứng | Giữ nguyên và chạy thực tế bằng Maven đạt 5/5 test pass |
