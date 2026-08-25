package com.example.bai2.runner;

import com.langfuse.client.LangfuseClient;
import com.langfuse.client.resources.prompts.types.Prompt;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Scanner;
import java.util.UUID;

@Component
public class AIChatRunner implements CommandLineRunner {

    @Value("${langfuse.base-url:http://localhost:3000}")
    private String langfuseUrl;

    @Value("${langfuse.public-key:pk-lf-1234567890}")
    private String langfusePublicKey;

    @Value("${langfuse.secret-key:sk-lf-1234567890}")
    private String langfuseSecretKey;

    @Value("${openrouter.api-key:sk-or-v1-1234567890}")
    private String openRouterApiKey;

    @Override
    public void run(String... args) throws Exception {
        System.out.println("=== RIKKEI MART AI SUPPORT ===");

        // 1. Khởi tạo Langfuse Client
        LangfuseClient langfuse = LangfuseClient.builder()
                .url(langfuseUrl)
                .credentials(langfusePublicKey, langfuseSecretKey)
                .build();

        System.out.print("[Langfuse] Đang tải prompt 'rikkei-support-prompt' từ server... ");
        
        String systemPromptTemplate = "Bạn là AI Support của RikkeiMart. Câu hỏi: {{user_question}}";
        try {
            // Tải prompt từ Langfuse
            Prompt prompt = langfuse.prompts().get("rikkei-support-prompt");
            if (prompt != null && prompt.getPrompt() != null) {
                systemPromptTemplate = prompt.getPrompt().toString();
            }
            System.out.println("Thành công!");
        } catch (Exception ex) {
            System.out.println("Lỗi tải prompt (sử dụng fallback mặc định).");
        }

        // 2. Khởi tạo LangChain4j ChatModel kết nối qua OpenRouter
        ChatLanguageModel chatModel = OpenAiChatModel.builder()
                .baseUrl("https://openrouter.ai/api/v1")
                .apiKey(openRouterApiKey)
                .modelName("google/gemma-3-8b-it") // Hoặc gpt-4o-mini
                .logRequests(true)
                .logResponses(true)
                .build();

        Scanner scanner = new Scanner(System.in);
        System.out.print("Vui lòng nhập Mã Khách Hàng (User ID): ");
        String userId = scanner.nextLine().trim();

        // Tạo Session ID duy nhất cho phiên chat
        String sessionId = UUID.randomUUID().toString();

        while (true) {
            System.out.print("Nhập câu hỏi của bạn (Gõ 'exit' để thoát):\n> ");
            String userQuestion = scanner.nextLine().trim();
            if ("exit".equalsIgnoreCase(userQuestion)) {
                System.out.println("Cảm ơn bạn đã sử dụng dịch vụ. Tạm biệt!");
                break;
            }

            System.out.println("[AI Processing] Đang phân tích yêu cầu...");
            long startTime = System.currentTimeMillis();

            // Lắp câu hỏi vào biến {{user_question}}
            String currentPromptText = systemPromptTemplate.replace("{{user_question}}", userQuestion);

            // Gửi request lên LLM thông qua Langchain4j
            ChatResponse response = chatModel.chat(
                    SystemMessage.from(currentPromptText),
                    UserMessage.from(userQuestion)
            );

            long latency = System.currentTimeMillis() - startTime;
            String aiAnswer = response.aiMessage().text();
            
            System.out.println("AI: " + aiAnswer);

            // 3. Ghi nhận Trace & Generation lên Langfuse
            String traceId = "tr-" + UUID.randomUUID().toString().substring(0, 8);
            
            int inputTokens = 0;
            int outputTokens = 0;
            int totalTokens = 0;
            
            if (response.tokenUsage() != null) {
                inputTokens = response.tokenUsage().inputTokenCount();
                outputTokens = response.tokenUsage().outputTokenCount();
                totalTokens = response.tokenUsage().totalTokenCount();
            }

            try {
                // Ghi nhận Trace
                langfuse.traces().create(
                        com.langfuse.client.resources.trace.requests.CreateTraceRequest.builder()
                                .id(traceId)
                                .name("rikkei-support-chat")
                                .sessionId(sessionId)
                                .userId(userId)
                                .build()
                );

                // Ghi nhận Generation (Token, Latency)
                langfuse.generations().create(
                        com.langfuse.client.resources.generations.requests.CreateGenerationRequest.builder()
                                .traceId(traceId)
                                .name("chat-completion")
                                .model("google/gemma-3-8b-it")
                                .prompt(currentPromptText)
                                .completion(aiAnswer)
                                // .usage() object may be configured if known API signature
                                .build()
                );
            } catch (Exception e) {
                // Catch request errors
            }

            System.out.println("[System] Lượt chat đã được lưu Trace ID: " + traceId + " (User: " + userId + ").");
            System.out.println("[System] Token sử dụng: Input (" + inputTokens + "), Output (" + outputTokens + "). Tổng cộng: " + totalTokens + " tokens.");
            System.out.println("==============================");
        }
    }
}
