package com.letslearn.springai.service;

import org.springframework.stereotype.Service;

import java.util.List;

public interface ChatRAGService {

    void saveData(List<String> list);
    String chatTemplate(String query, String userId);
    String chatTemplate1(String query, String userId);
}
