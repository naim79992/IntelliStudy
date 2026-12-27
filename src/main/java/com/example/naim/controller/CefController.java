package com.example.naim.controller;

import com.example.naim.cef.agent.McpAgentLayer;
import com.example.naim.cef.model.Edge;
import com.example.naim.cef.model.Node;
import com.example.naim.cef.store.GraphStore;
import com.example.naim.common.RateLimited;
import com.example.naim.dto.AgentRouteRequest;
import com.example.naim.dto.ApiResponse;
import com.example.naim.enums.FeatureEnum;
import com.example.naim.security.SecurityUtils;
import com.example.naim.security.UserPrincipal;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/cef")
@RequiredArgsConstructor
public class CefController {

    private final McpAgentLayer mcpAgentLayer;
    private final GraphStore    graphStore;

    @PostMapping("/agent/route")
    @RateLimited(feature = FeatureEnum.ASK)
    public ResponseEntity<ApiResponse<McpAgentLayer.AgentResponse>> handleAgentIntent(
            @Valid @RequestBody AgentRouteRequest request,
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);
        McpAgentLayer.AgentResponse response = mcpAgentLayer.routeAndExecute(request.intent(), scopeKey);
        return ResponseEntity.ok(ApiResponse.ok(response));
    }

    @GetMapping("/graph/nodes")
    public ResponseEntity<ApiResponse<List<Node>>> getGraphNodes(
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);
        return ResponseEntity.ok(ApiResponse.ok(graphStore.findNodesByDocId(scopeKey)));
    }

    @GetMapping("/graph/edges")
    public ResponseEntity<ApiResponse<List<Edge>>> getGraphEdges(
            HttpSession session,
            @AuthenticationPrincipal UserPrincipal principal) {
        String scopeKey = SecurityUtils.resolveScopeKey(principal, session);
        return ResponseEntity.ok(ApiResponse.ok(graphStore.findEdgesByDocId(scopeKey)));
    }
}
