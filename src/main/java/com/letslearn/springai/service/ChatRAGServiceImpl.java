package com.letslearn.springai.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;

import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ChatRAGServiceImpl implements ChatRAGService {

    /*
     * Logger for debugging RAG flow.
     *
     * Mainly useful for:
     * - checking what context was retrieved
     * - verifying whether vector search is returning useful chunks
     * - comparing manual RAG vs advisor-based RAG behavior
     */
    private static final Logger logger =
            LoggerFactory.getLogger(ChatRAGServiceImpl.class);

    /*
     * ChatClient is used to build and execute the final AI request.
     *
     * In this class, ChatClient is not doing retrieval itself.
     * Retrieval happens through VectorStore, and then ChatClient uses
     * the retrieved context to generate the final answer.
     */
    private final ChatClient chatClient;

    /*
     * VectorStore is the abstraction over the embedding-backed store
     * that holds your indexed documents.
     *
     * Typical responsibilities:
     * - store document embeddings
     * - run similarity search against a user query
     * - return the most relevant documents
     */
    private final VectorStore vectorStore;

    public ChatRAGServiceImpl(ChatClient chatClient, VectorStore vectorStore) {
        this.chatClient = chatClient;
        this.vectorStore = vectorStore;
    }

    /*
     * External system prompt file.
     *
     * In a RAG flow, the system prompt often contains instructions like:
     * - answer only from provided context
     * - do not hallucinate
     * - say when information is not found
     */
    @Value("classpath:prompts/system-message.st")
    private Resource systemMessage;

    /*
     * External user prompt file.
     *
     * Usually contains the actual question template such as:
     * "Answer the following question: {query}"
     */
    @Value("classpath:prompts/user-message.st")
    private Resource userMessage;

    /*
     * --------------------------------------------------------------
     * CONCEPT 1: Save raw text into the vector store
     * --------------------------------------------------------------
     *
     * This method converts plain text strings into Spring AI Document
     * objects and stores them in the vector database.
     *
     * Why Document?
     * Spring AI vector stores work with Document objects because a document
     * can hold both text and optional metadata. [web:113][web:111]
     */
    @Override
    public void saveData(List<String> list) {

        List<Document> documentList = list.stream()
                .map(Document::new)
                .collect(Collectors.toList());
        /*
         * Convert each plain String into a Document object.
         *
         * Example:
         * "Spring AI supports advisors"
         * becomes
         * new Document("Spring AI supports advisors")
         */

        this.vectorStore.add(documentList);
        /*
         * Add all documents to the vector store.
         *
         * Behind the scenes, the vector store implementation typically:
         * - generates embeddings for the text
         * - stores vectors plus original text
         * - makes them searchable via similarity search
         */
    }

    /*
     * --------------------------------------------------------------
     * CONCEPT 2: Manual RAG
     * --------------------------------------------------------------
     *
     * This method implements Retrieval-Augmented Generation manually.
     *
     * Flow:
     * 1. Build a SearchRequest from the user query
     * 2. Run similarity search on the vector store
     * 3. Extract matching document text
     * 4. Join the retrieved text into one context string
     * 5. Inject that context into the system prompt
     * 6. Ask the model to answer the user query using that context
     *
     * This approach is good for learning because you can clearly see
     * each step of RAG instead of hiding retrieval inside an advisor. [web:113][web:115]
     */
    @Override
    public String chatWithManualRag(String query, String userId) {

        SearchRequest searchRequest = SearchRequest.builder()
                .topK(3)
                .similarityThreshold(0.6)
                .query(query)
                .build();
        /*
         * Build the search request used for vector similarity search.
         *
         * Meaning of settings:
         * - query(query): the user's question used to find similar documents
         * - topK(3): return at most 3 best-matching documents
         * - similarityThreshold(0.6): keep only documents whose similarity
         *   score is >= 0.6
         *
         * Spring AI documents similarityThreshold as a client-side
         * post-filter in the range [0,1]. [web:110][web:113]
         */

        List<Document> documents = this.vectorStore.similaritySearch(searchRequest);
        /*
         * Retrieve documents from the vector store that are semantically
         * similar to the incoming user query.
         *
         * This is the retrieval step of RAG. [web:113][web:115]
         */

        List<String> documentList = documents.stream()
                .map(Document::getText)
                .toList();
        /*
         * Extract only the raw text from each retrieved Document.
         *
         * Why:
         * The model ultimately needs text context, not Document objects.
         */

        String contextData = String.join(", ", documentList);
        /*
         * Merge all retrieved text chunks into one String.
         *
         * This combined string is then injected into the prompt so the
         * model can use it as grounding context while answering.
         *
         * Small note:
         * Joining with line breaks is often cleaner than commas for RAG,
         * because separate chunks stay easier to read.
         */

        logger.info("Context Data : {}", contextData);
        /*
         * Log retrieved context for debugging.
         *
         * Very useful while tuning:
         * - topK
         * - similarityThreshold
         * - chunk quality
         */

        return chatClient
                .prompt()
                // Start building the final chat request

                .system(system -> system
                        .text(this.systemMessage)
                        .param("documents", contextData))
                /*
                 * Load the system prompt file and inject retrieved context
                 * into the {documents} placeholder.
                 *
                 * This means the system prompt can contain instructions like:
                 * "Use only the following documents: {documents}"
                 */

                .user(user -> user
                        .text(this.userMessage)
                        .param("query", query))
                /*
                 * Load the user prompt template and inject the actual question
                 * into the {query} placeholder.
                 */

                .call()
                /*
                 * Execute the final LLM request after retrieval is complete.
                 */

                .content();
        /*
         * Return only the generated plain-text answer.
         */
    }

    /*
     * --------------------------------------------------------------
     * CONCEPT 3: Advisor-based RAG
     * --------------------------------------------------------------
     *
     * This method uses Spring AI's built-in QuestionAnswerAdvisor instead
     * of manually calling similaritySearch(...) and injecting context.
     *
     * Flow:
     * 1. Build SearchRequest
     * 2. Attach QuestionAnswerAdvisor to ChatClient
     * 3. Advisor automatically queries the vector store
     * 4. Advisor appends retrieved context to the user prompt
     * 5. Model answers using retrieved information
     *
     * Spring AI documents QuestionAnswerAdvisor as retrieving context from
     * a vector store and appending it to the user text. [web:115][web:112][web:64]
     */
    @Override
    public String chatWithAdvisorBasedRag(String query, String userId) {

        SearchRequest searchRequest = SearchRequest.builder()
                .topK(3)
                .similarityThreshold(0.6)
                .query(query)
                .build();
        /*
         * Build the search request that the QuestionAnswerAdvisor will use.
         *
         * Compared to the manual method:
         * - topK is 10 here instead of 3
         * - this gives the advisor a larger retrieval set
         *
         * Whether this is better depends on your data quality.
         * More documents can improve recall, but too many can also add noise.
         */

        return chatClient
                .prompt()
                .advisors(QuestionAnswerAdvisor.builder(vectorStore)
                        .searchRequest(searchRequest)
                        .build())
                /*
                 * Attach a QuestionAnswerAdvisor to this request.
                 *
                 * What it does:
                 * - uses the provided VectorStore
                 * - runs similarity search using the SearchRequest
                 * - appends retrieved context to the user text automatically
                 *
                 * This is Spring AI's built-in RAG shortcut. [web:115][web:112]
                 */
                .user(user -> user
                        .text(this.userMessage)
                        .param("query", query))
                /*
                 * Provide only the user question template.
                 *
                 * Unlike the manual method, you do not manually inject the
                 * retrieved documents here because the advisor handles that.
                 */
                .call()
                /*
                 * Execute the AI request.
                 *
                 * During this call, the QuestionAnswerAdvisor performs the
                 * retrieval step before the final model response is generated.
                 */
                .content();
        /*
         * Return only the final plain-text answer.
         */
    }

    @Override
    public String chatWithAdvisorBasedRag1(String query, String userId) {

        RetrievalAugmentationAdvisor advisor = RetrievalAugmentationAdvisor.builder()
                .documentRetriever(VectorStoreDocumentRetriever
                        .builder()
                        .vectorStore(this.vectorStore)
                        .topK(3)
                        .similarityThreshold(0.5)
                        .build())
                .queryAugmenter(ContextualQueryAugmenter
                        .builder()
                        .allowEmptyContext(true)
                        .build())
                .build();

        return chatClient
                .prompt()
                .advisors(advisor)
                .user(user -> user
                        .text(this.userMessage)
                        .param("query", query))
                .call()
                .content();

    }
}


/*
        | Method             | Main concept                                                                                                                           |
        | ------------------ | -------------------------------------------------------------------------------------------------------------------------------------- |
        | saveData(...)      | Converts plain text into Document objects and stores them in the vector store for later semantic retrieval. docs.spring+1              |
        | chatTemplate(...)  | Manual RAG: you explicitly search the vector store, extract text, build context, and inject it into the prompt yourself. docs.spring+1 |
        | chatTemplate1(...) | Advisor-based RAG: QuestionAnswerAdvisor performs retrieval and prompt augmentation automatically. docs.spring+1                       |*/

/*Important difference between the two chat methods

In chatTemplate(...), you control the full RAG pipeline manually, so it is easier to debug and understand each stage.
In chatTemplate1(...), Spring AI hides retrieval inside QuestionAnswerAdvisor, which is cleaner and shorter but less explicit for learning.

// Manual RAG = retrieve documents yourself and inject them into the prompt; QuestionAnswerAdvisor = let Spring AI do that retrieval-and-append step automatically. */


