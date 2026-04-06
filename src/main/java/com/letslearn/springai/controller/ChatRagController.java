package com.letslearn.springai.controller;

import com.letslearn.springai.helper.Helper;
import com.letslearn.springai.service.ChatRAGService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/rag")
public class ChatRagController {

    @Autowired
    private ChatRAGService chatRAGService;

    public ChatRagController(ChatRAGService chatRAGService) {
        this.chatRAGService = chatRAGService;
    }

    @GetMapping("/load-data")
    public ResponseEntity<String> loadDataToVectorDb(){
        this.chatRAGService.saveData(Helper.getData());
        return ResponseEntity.ok("Loaded");
    }

    @GetMapping("/chat-with-manual-rag")
    public ResponseEntity<String> chatWithManualRag(
            @RequestParam(name = "query", required = false) String query,
            @RequestHeader(name="userId") String userID) {

        // Delegate the request to the advisor-based service method.
        String response = chatRAGService.chatWithManualRag(query, userID);

        // Return the generated response as HTTP 200 OK.
        return ResponseEntity.ok(response);
    }

    @GetMapping("/chat-with-advisor-rag")
    public ResponseEntity<String> chatWithAdvisorBasedRag(
            @RequestParam(name = "query", required = false) String query,
            @RequestHeader(name="userId") String userID) {

        // Delegate the request to the advisor-based service method.
        String response = chatRAGService.chatWithAdvisorBasedRag(query, userID);

        // Return the generated response as HTTP 200 OK.
        return ResponseEntity.ok(response);
    }

    @GetMapping("/chat-with-advisor-rag1")
    public ResponseEntity<String> chatWithAdvisorBasedRag1(
            @RequestParam(name = "query", required = false) String query,
            @RequestHeader(name="userId") String userID) {

        // Delegate the request to the advisor-based service method.
        String response = chatRAGService.chatWithAdvisorBasedRag1(query, userID);

        // Return the generated response as HTTP 200 OK.
        return ResponseEntity.ok(response);
    }
}
