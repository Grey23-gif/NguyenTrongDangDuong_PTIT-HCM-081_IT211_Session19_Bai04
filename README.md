# BT4 - Phân tích rủi ro và chiến lược bảo vệ Refresh Token

## 1. Tổng quan

Refresh Token giúp người dùng duy trì đăng nhập lâu dài mà không phải nhập lại mật khẩu liên tục. Tuy nhiên, chính vì có tuổi thọ dài nên nó là mục tiêu rất hấp dẫn với kẻ tấn công. Nếu bị lộ, kẻ xấu có thể liên tục xin Access Token mới và duy trì quyền truy cập trong thời gian dài.

Trong bối cảnh ứng dụng tài chính - ngân hàng, rủi ro này đặc biệt nghiêm trọng vì nó có thể dẫn đến truy cập trái phép vào dữ liệu cá nhân, lịch sử giao dịch và thậm chí là hành vi gian lận tài chính.

## 2. Các kịch bản Refresh Token bị đánh cắp hoặc lạm dụng

### Kịch bản 1 - XSS đánh cắp token từ LocalStorage hoặc SessionStorage

Nếu frontend lưu Refresh Token trong `localStorage` hoặc `sessionStorage`, một lỗ hổng XSS có thể cho phép kẻ tấn công chèn JavaScript để đọc token và gửi về máy chủ của chúng.

Đặc điểm nguy hiểm:

- Không cần phá TLS.
- Chỉ cần chèn được script vào trình duyệt nạn nhân.
- Nếu token có tuổi thọ dài, kẻ tấn công có thể duy trì truy cập rất lâu.

### Kịch bản 2 - Man-in-the-Middle khi truyền tải không an toàn

Nếu client hoặc server dùng HTTP thuần, hoặc có cấu hình TLS yếu, token có thể bị chặn bắt trong quá trình truyền.

Nguồn rủi ro:

- Wi-Fi công cộng
- Proxy độc hại
- Thiết bị cài chứng chỉ giả

Khi lấy được Refresh Token, kẻ tấn công không cần mật khẩu nhưng vẫn có thể tiếp tục tạo Access Token mới.

### Kịch bản 3 - Lưu trữ không an toàn trên thiết bị client

Refresh Token có thể bị lộ do:

- thiết bị root/jailbreak
- malware đọc bộ nhớ ứng dụng
- backup không mã hóa
- extension độc hại trên trình duyệt

Vấn đề không chỉ nằm ở ứng dụng web. Ứng dụng mobile hoặc desktop lưu token không an toàn cũng có cùng rủi ro.

### Kịch bản 4 - Lộ token qua log, crash dump hoặc công cụ giám sát

Một sai lầm phổ biến là log nguyên token khi debug lỗi. Nếu hệ thống log tập trung, nhiều người hoặc nhiều dịch vụ có thể đọc được token.

Đây là kiểu lộ lọt âm thầm, khó phát hiện nhưng rất nguy hiểm.

## 3. Hậu quả khi Refresh Token bị lộ

Nếu kẻ tấn công có Refresh Token còn hiệu lực, hậu quả thường nặng hơn Access Token bị lộ:

- Có thể liên tục tạo Access Token mới.
- Có thể duy trì quyền truy cập lâu dài mà không cần mật khẩu.
- Rất khó phát hiện nếu hành vi sử dụng giống người dùng thật.
- Việc đổi mật khẩu chưa chắc cắt ngay phiên nếu hệ thống không ràng buộc chặt Refresh Token với trạng thái tài khoản.
- Nếu hệ thống không có rotation hoặc phát hiện reuse, attacker và người dùng thật có thể cùng luân phiên làm mới token.

Trong hệ thống ngân hàng, điều này có thể dẫn tới:

- xem số dư, thông tin định danh, lịch sử giao dịch
- tải chứng từ nội bộ
- thực hiện giao dịch trái phép nếu các tầng kiểm soát khác yếu

## 4. Đánh giá cơ chế revoke token hiện tại

Tài liệu gốc thường mô tả revoke theo hướng:

- đánh dấu token bị thu hồi
- xóa token khỏi kho lưu trữ
- từ chối các yêu cầu refresh dùng token đó

Cơ chế này có ích nhưng chưa đủ trong các tình huống tấn công phức tạp.

### Điểm mạnh

- Đơn giản, dễ hiểu, dễ triển khai.
- Phù hợp khi người dùng chủ động logout.
- Giảm hiệu quả của token đã biết là không còn được phép dùng.

### Hạn chế

1. Phản ứng chậm nếu attacker dùng token trước khi hệ thống kịp revoke.
2. Nếu không áp dụng rotating refresh token, attacker có thể giữ cùng một token quá lâu.
3. Nếu có rotation nhưng không phát hiện reuse, attacker có thể đổi token cũ lấy token mới trước nạn nhân.
4. Nếu chỉ revoke Refresh Token mà không có cơ chế cắt Access Token hiện tại, attacker vẫn dùng Access Token đang còn hạn.
5. Nếu revoke được lưu ở nơi tra cứu chậm hoặc không đồng bộ giữa các node, hệ thống phân tán có thể phản ứng không nhất quán.

### Tình huống nguy hiểm điển hình

Người dùng thật và attacker cùng giữ một Refresh Token. Attacker dùng token trước để xin một Refresh Token mới. Sau đó người dùng logout và revoke token cũ. Nếu hệ thống chỉ thu hồi token ban đầu mà không kiểm soát token đã xoay vòng, attacker vẫn còn quyền truy cập thông qua token mới.

Đây là lý do chỉ "xóa token cũ" là chưa đủ cho sản phẩm thực tế.

## 5. Đề xuất chiến lược bảo vệ nâng cao

### Chiến lược 1 - Lưu Refresh Token trong HTTP-only, Secure, SameSite cookie

Đây là cách phù hợp hơn `localStorage`.

Lợi ích:

- JavaScript không đọc được token nếu có XSS, giảm rủi ro đánh cắp trực tiếp.
- Cookie `Secure` buộc chỉ truyền qua HTTPS.
- `SameSite` giúp giảm nguy cơ CSRF.

Lưu ý:

- Nếu dùng `SameSite=None` cho cross-site, bắt buộc đi cùng `Secure`.
- Vẫn cần CSRF defense phù hợp nếu ứng dụng dùng cookie tự động gửi theo request.

### Chiến lược 2 - Bắt buộc HTTPS/TLS và siết chặt transport security

Biện pháp cần có:

- Chỉ cho phép HTTPS
- Bật HSTS
- Tắt TLS yếu và cipher lỗi thời
- Kiểm soát chứng chỉ

Điều này giảm mạnh nguy cơ MITM và đánh cắp token trên đường truyền.

### Chiến lược 3 - Rotating Refresh Token kèm phát hiện reuse

Đây là biện pháp rất quan trọng.

Cách làm:

1. Mỗi lần refresh thành công, cấp Refresh Token mới.
2. Token cũ bị vô hiệu hóa ngay.
3. Nếu token cũ bị dùng lại, coi đó là tín hiệu compromise.
4. Thu hồi toàn bộ chuỗi phiên liên quan và buộc đăng nhập lại.

Lợi ích:

- Rút ngắn cửa sổ khai thác.
- Phát hiện được việc cùng một token bị dùng bởi nhiều bên.
- Hiệu quả hơn nhiều so với token tĩnh sống dài.

### Chiến lược 4 - Ràng buộc token với thiết bị, phiên và tín hiệu rủi ro

Nên lưu thêm metadata:

- `deviceId`
- IP gần nhất
- user-agent
- thời điểm refresh gần nhất
- địa lý hoặc vùng mạng nếu phù hợp

Khi thấy bất thường như:

- đổi IP đột ngột giữa hai quốc gia
- user-agent thay đổi bất hợp lý
- refresh quá dày

hệ thống có thể:

- yêu cầu đăng nhập lại
- khóa phiên
- cảnh báo người dùng

### Chiến lược 5 - Danh sách đen, version hóa phiên và thu hồi tức thời

Ngoài revoke theo từng token, nên có:

- `sessionVersion` hoặc `tokenVersion` theo người dùng
- `revokedAt` để cắt hiệu lực token phát hành trước một thời điểm

Khi nghi ngờ lộ lọt:

- tăng `tokenVersion`
- hoặc cập nhật `revokedAt`

Khi đó mọi Access Token và Refresh Token cũ đều bị loại nhanh mà không cần dò từng token thủ công.

### Chiến lược 6 - Giám sát, cảnh báo và giới hạn tốc độ

Nên có:

- rate limit cho endpoint refresh
- cảnh báo khi nhiều refresh thất bại
- cảnh báo khi một token bị reuse
- dashboard theo dõi số phiên hoạt động và số token bị revoke

Đây là lớp phòng thủ giúp phát hiện tấn công sớm thay vì chỉ phản ứng sau khi thiệt hại đã xảy ra.

## 6. So sánh nhanh các nơi lưu token phía client

### LocalStorage

Ưu điểm:

- Dễ dùng

Nhược điểm:

- Bị JavaScript đọc được
- Rủi ro cao nếu có XSS

Kết luận: không phù hợp để lưu Refresh Token trong hệ thống nhạy cảm.

### SessionStorage

Ưu điểm:

- Sống ngắn hơn LocalStorage

Nhược điểm:

- Vẫn bị JavaScript đọc được
- Vẫn thua HTTP-only cookie về mặt chống XSS

Kết luận: đỡ hơn LocalStorage ở vòng đời, nhưng chưa đủ an toàn cho Refresh Token.

### Cookie

Nếu dùng `HttpOnly + Secure + SameSite`:

- khó bị JavaScript lấy trực tiếp
- phù hợp hơn cho Refresh Token

Kết luận: là phương án thực tế tốt hơn cho web app, nếu đi kèm CSRF strategy đúng.

## 7. Quy trình phản ứng khi nghi ngờ Refresh Token bị lộ

1. Thu hồi token hoặc toàn bộ chuỗi token liên quan.
2. Vô hiệu hóa các phiên phát hành trước `revokedAt`.
3. Ghi nhận sự kiện bảo mật.
4. Cảnh báo người dùng.
5. Buộc xác thực lại nếu mức rủi ro cao.
6. Điều tra IP, user-agent, thiết bị, thời gian sử dụng.

## 8. Kết luận

Refresh Token giúp trải nghiệm người dùng tốt hơn, nhưng nếu quản lý yếu thì nó trở thành điểm đột phá lớn nhất trong toàn bộ kiến trúc xác thực.

Trong môi trường sản phẩm thực tế, cơ chế revoke cơ bản là chưa đủ. Hệ thống nên kết hợp nhiều lớp bảo vệ:

- lưu trữ an toàn bằng HTTP-only cookie
- bảo vệ truyền tải bằng HTTPS/TLS chặt chẽ
- rotating refresh token kèm phát hiện reuse
- ràng buộc theo thiết bị và tín hiệu bất thường
- khả năng thu hồi tức thời trên diện rộng
- giám sát và cảnh báo liên tục

Đó mới là hướng tiếp cận phù hợp với ứng dụng tài chính hoặc ngân hàng, nơi bảo mật tài khoản là ưu tiên tuyệt đối.
