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

    @GetMapping("/chat")
    public ResponseEntity<String> chat(
            @RequestParam(name = "query", required = false) String query,
            @RequestHeader(name="userId") String userID) {

        // Delegate the request to the advisor-based service method.
        String response = chatRAGService.chatTemplate(query, userID);

        // Return the generated response as HTTP 200 OK.
        return ResponseEntity.ok(response);
    }

    @GetMapping("/chat1")
    public ResponseEntity<String> chat1(
            @RequestParam(name = "query", required = false) String query,
            @RequestHeader(name="userId") String userID) {

        // Delegate the request to the advisor-based service method.
        String response = chatRAGService.chatTemplate1(query, userID);

        // Return the generated response as HTTP 200 OK.
        return ResponseEntity.ok(response);
    }
}
