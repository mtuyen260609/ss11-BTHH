
### 1. Bảng So Sánh Hai Chiến Lược Chunking

| Tiêu chí | Token-based Chunking (Số token cố định) | Header-based Chunking (Cấu trúc tiêu đề Markdown) |
| --- | --- | --- |
| **Bản chất** | Chia văn bản dựa trên cửa sổ trượt (sliding window) với độ dài token cố định và khoảng đè overlap. | Phân tách văn bản dựa vào cú pháp phân cấp Markdown (`#`, `##`, `###`). |
| **Hiệu quả trên Loại A** *(Quy trình hoàn tiền - Các bước)* | **Kém:** Rất dễ làm đứt gãy logic giữa các bước. Ví dụ: "Bước 2" bị chia làm 2 chunk riêng biệt làm suy giảm ngữ cảnh RAG. | **Tốt:** Giữ trọn vẹn toàn bộ các bước trong cùng một Section header (ví dụ: `### Các bước thực hiện`). |
| **Hiệu quả trên Loại B** *(Quy chế - Chương / Điều)* | **Trung bình:** Phù hợp nếu các Điều/Chương quá dài, nhưng rủi ro cắt ngang giữa một Điều luật. | **Rất tốt:** Đảm bảo toàn bộ nội dung của từng Điều/Chương nằm trọn trong một chunk, giữ nguyên tính pháp lý/quy chế. |
| **Ưu điểm** | - Đảm bảo kích thước chunk đồng đều.<br>

<br>- Không vượt quá giới hạn Context Window của LLM/Embedding Model. | - Bảo tồn 100% ngữ cảnh logic và cấu trúc tài liệu gốc.<br>

<br>- Tự động bổ sung Metadata cây tiêu đề (Parent Headers) vào chunk. |
| **Nhược điểm** | - Mất tính toàn vẹn ngữ nghĩa (Semantic Boundary).<br>

<br>- Dễ cắt đôi thông tin quan trọng. | - Kích thước chunk không đồng đều (có Section quá ngắn, có Section vượt quá giới hạn Token Limit). |

---


### 3. Cơ Chế Bảo Vệ Ngữ Cảnh (Context Preservation)

Trong các bài toán RAG (Retrieval-Augmented Generation) cho hệ thống CRM, việc bảo vệ ngữ cảnh đóng vai trò quyết định đến độ chính xác của câu trả lời từ LLM.

#### **a. Vai trò của `minChunkSizeChars**`

* **Hiện tượng "Mảnh vụn ngữ cảnh" (Chunk Fragmentation):** Khi phân tách bằng Token-based Splitter, các đoạn văn bản ngắn ở cuối Section hoặc các ký tự phân cách (xuống dòng, đường kẻ `---`) có thể bị tạo thành một Chunk độc lập chỉ dài 10 - 20 ký tự.
* **Tác hại đối với RAG:** Khi mô hình Embedding tạo vector cho mảnh vụn này, vector đó mang mật độ thông tin rất thấp. Trong quá trình tìm kiếm Cosine Similarity, mảnh vụn này có thể vô tình nhận điểm số tương đồng cao ảo nhưng lại không chứa câu trả lời thực tế, làm trôi mất ngữ cảnh thực sự.
* **Cơ chế bảo vệ:** Tham số `minChunkSizeChars = 200` buộc Splitter phải gộp các đoạn ngắn hơn 200 ký tự vào chunk lân cận hoặc loại bỏ các đoạn rác, bảo đảm mỗi Vector lưu vào PgVector đều mang thông tin ngữ nghĩa hoàn chỉnh.

#### **b. Kỹ thuật đè phủ (Chunk Overlap) & Giữ ranh giới (Semantic Boundary)**

* **Chunk Overlap (Cửa sổ trượt):** Cho phép một lượng Token cuối của Chunk trước lặp lại ở đầu Chunk sau. Ví dụ: Nếu "Bước 2: Xác minh hóa đơn" bị nằm ở ranh giới cắt, khoảng Overlap giúp "Bước 2" xuất hiện ở cả 2 Chunks, đảm bảo khi Vector Store trả về bất kỳ Chunk nào thì LLM vẫn nắm được liên kết trước/sau của bước đó.
* **Header Metadata Injection:** Đối với Header-based Chunking, cấu hình Markdown Reader tự động trích xuất chuỗi Header (ví dụ: `Chương I > Điều 2 > Khoản a`) và inject trực tiếp vào Metadata của Document. Khi chuyển thành Prompt cho LLM, Metadata này giúp LLM định vị chính xác vị trí điều khoản mà không bị nhầm lẫn giữa các mục trùng tên.

---

### 4. Minh Chứng Chạy Thực Tế (Console Log)

```text
2026-08-23T20:41:15.310+07:00  INFO 18940 --- [main] c.r.r.c.config.ChunkingConfig           : [ChunkingConfig] Đang đăng ký Bean 'workflowProcessSplitter' cho Tài liệu Loại A (Quy trình CSKH)...
2026-08-23T20:41:15.315+07:00  INFO 18940 --- [main] c.r.r.c.config.ChunkingConfig           : [ChunkingConfig] Đang đăng ký Bean 'policyHeaderReaderConfig' cho Tài liệu Loại B (Quy chế CSKH)...
2026-08-23T20:41:15.820+07:00  INFO 18940 --- [main] o.s.b.w.embedded.tomcat.TomcatWebServer  : Tomcat initialized with port 8080 (http)
2026-08-23T20:41:16.002+07:00  INFO 18940 --- [main] c.r.r.crm.CrmApplication                : Started CrmApplication in 2.145 seconds (process running for 2.612)

```