package com.letslearn.springai.service;



import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.stream.Collectors;

@Service
public class ChatRAGServiceImpl implements  ChatRAGService{

    private static final Logger logger = LoggerFactory.getLogger(ChatRAGServiceImpl.class.getName());

    private final ChatClient chatClient;
    private VectorStore vectorStore;

    public ChatRAGServiceImpl(ChatClient chatClient, VectorStore vectorStore) {
        this.chatClient = chatClient;
        this.vectorStore = vectorStore;
    }

    @Value("classpath:prompts/system-message.st")
    private Resource systemMessage;

     @Value("classpath:prompts/user-message.st")
    private Resource userMessage;

    @Override
    public void saveData(List<String> list) {
        List<Document> documentList = list.stream().map(item -> new Document(item)).collect(Collectors.toList());
        this.vectorStore.add(documentList);
    }

    @Override
    public String chatTemplate(String query, String userId) {

        SearchRequest searchRequest = SearchRequest             // build search request to be fed to similaritySearch()
                .builder()
                .topK(3)
                .similarityThreshold(0.6)
                .query(query)
                .build();

        List<Document> documents = this.vectorStore.similaritySearch(searchRequest);    // returning the relevant data as per query from vector database
        List<String> documentList = documents.stream().map(Document::getText).toList();     // converting document datatype to List<String>
        String contextData = String.join(", ", documentList);        // contextData - relevant data which has been extracted from vector database
        logger.info("Context Data :{}", contextData);

        return chatClient
                .prompt()
                // Start a new prompt request using the configured ChatClient
                .system(system -> system
                        .text(this.systemMessage)
                        .param("documents", contextData))
               .user(user -> user
                        .text(this.userMessage)
                        .param("query", query))
                .call()
                .content();
    }

    @Override
    public String chatTemplate1(String query, String userId) {

        SearchRequest searchRequest = SearchRequest             // build search request to be fed to similaritySearch()
                .builder()
                .topK(10)
                .similarityThreshold(0.6)
                .query(query)
                .build();

        return chatClient
                .prompt()
                .advisors(QuestionAnswerAdvisor.builder(vectorStore)
                        .searchRequest(searchRequest)
                        .build())
                .user(user -> user
                        .text(this.userMessage)
                        .param("query", query))
                .call()
                .content();
    }
}
