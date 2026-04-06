package com.letslearn.springai.service;

import org.springframework.stereotype.Service;

import java.util.List;

public interface ChatRAGService {

    void saveData(List<String> list);
    String chatWithManualRag(String query, String userId);
    String chatWithAdvisorBasedRag(String query, String userId);
    String chatWithAdvisorBasedRag1(String query, String userId);

}
