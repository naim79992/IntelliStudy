package com.example.naim.workspace;

import com.example.naim.controller.GlobalExceptionHandler;
import com.example.naim.model.User;
import com.example.naim.rag.HybridWorkspaceRetriever;
import com.example.naim.security.UserPrincipal;
import com.example.naim.service.interfaces.AiService;
import com.example.naim.service.interfaces.ConversationInterface;
import com.example.naim.workspace.controller.WorkspaceController;
import com.example.naim.workspace.model.StudyWorkspace;
import com.example.naim.workspace.service.WorkspaceDocumentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class WorkspaceControllerTest {

    @Mock private WorkspaceDocumentService workspaceService;
    @Mock private HybridWorkspaceRetriever retriever;
    @Mock private AiService aiService;
    @Mock private ConversationInterface conversationService;
    @Mock private AsyncTaskExecutor executor;

    @InjectMocks private WorkspaceController controller;

    private MockMvc mockMvc;
    private UserPrincipal principal;

    @BeforeEach
    void setup() {
        User user = User.builder().id(1L).email("test@intellistudy.com").fullName("Test User").build();
        principal = new UserPrincipal(user);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
            .setControllerAdvice(new GlobalExceptionHandler())
            .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                @Override
                public boolean supportsParameter(MethodParameter parameter) {
                    return parameter.getParameterType().equals(UserPrincipal.class);
                }

                @Override
                public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                              NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                    return principal;
                }
            })
            .build();
    }

    @Test
    void createWorkspaceRejectsBlankNameWith400() throws Exception {
        mockMvc.perform(post("/api/workspaces")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void listWorkspacesReturnsUserWorkspaces() throws Exception {
        StudyWorkspace ws = StudyWorkspace.builder().id(5L).name("OS Prep").description("Notes").build();
        when(workspaceService.listWorkspaces(any())).thenReturn(List.of(ws));

        mockMvc.perform(get("/api/workspaces"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data[0].name").value("OS Prep"));
    }

    @Test
    void askWorkspaceReturnsAnswerAndCitations() throws Exception {
        when(workspaceService.getOwnedWorkspace(any(), eq(5L)))
            .thenReturn(StudyWorkspace.builder().id(5L).name("OS Prep").build());
        when(retriever.retrieve(5L, "What is paging?", 4)).thenReturn(
            new HybridWorkspaceRetriever.RetrievalResult(
                "[Source: os.pdf, Page 2]\nPaging is memory management.",
                List.of(new HybridWorkspaceRetriever.CitationChunk(1L, 2L, "os.pdf", 2, "Paging...", 0.9))
            )
        );
        when(conversationService.buildHistoryBlock(any(), eq("ws_5"), any())).thenReturn("");
        when(aiService.askWithContextAndHistory(any(), eq(""), eq("What is paging?")))
            .thenReturn("Paging is a memory management scheme.");

        mockMvc.perform(post("/api/workspaces/5/ask")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"What is paging?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.answer").value("Paging is a memory management scheme."))
            .andExpect(jsonPath("$.data.citations[0].fileName").value("os.pdf"));
    }
}
