package com.example.bai2.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class ChunkingConfig {

    /**
     * TextSplitter cho Tài liệu Loại A (Quy trình hoàn tiền)
     */
    @Bean(name = "workflowProcessSplitter")
    public TokenTextSplitter workflowProcessSplitter() {
        log.info("[ChunkingConfig] Đang đăng ký Bean 'workflowProcessSplitter' cho Tài liệu Loại A...");
        return new TokenTextSplitter(
                800,   // chunkSize
                200,   // minChunkSizeChars
                10,    // minChunkLengthToEmbed
                10000, // maxTokens
                true   // keepSeparator
        );
    }

    /**
     * Cấu hình Header-based Reader cho Tài liệu Loại B (Quy chế khách hàng thân thiết)
     */
    @Bean(name = "policyHeaderReaderConfig")
    public MarkdownDocumentReaderConfig policyHeaderReaderConfig() {
        log.info("[ChunkingConfig] Đang đăng ký Bean 'policyHeaderReaderConfig' cho Tài liệu Loại B...");
        return MarkdownDocumentReaderConfig.builder()
                .withHorizontalRuleCreateDocument(true)
                .build();
    }
}