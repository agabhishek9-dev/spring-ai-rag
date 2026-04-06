package com.letslearn.springai;

import com.letslearn.springai.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class SpringAiRagApplicationTests {

	@Autowired
	private ChatService chatService;

//	@Test
//	void saveDataToVectorDatabase() {
//		System.out.println("Saving data to database");
//		chatService.sa
//	}
}
