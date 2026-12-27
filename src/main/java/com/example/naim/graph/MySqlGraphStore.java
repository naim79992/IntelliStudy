package com.example.naim.graph;

import com.example.naim.cef.model.Edge;
import com.example.naim.cef.model.Node;
import com.example.naim.cef.store.GraphStore;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class MySqlGraphStore implements GraphStore {

    private final JdbcTemplate jdbc;

    @Override
    public void saveNode(Node node) {
        String sql = """
            INSERT INTO knowledge_nodes (id, doc_id, label, type, frequency)
            VALUES (?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE frequency = frequency + 1
            """;
        jdbc.update(sql, node.getId(), node.getDocId(), node.getLabel(), node.getType(), node.getFrequency());
    }

    @Override
    public List<Node> findNodesByDocId(String docId) {
        String sql = "SELECT id, doc_id, label, type, frequency FROM knowledge_nodes WHERE doc_id = ? ORDER BY frequency DESC";
        return jdbc.query(sql, (rs, rowNum) -> new Node(
            rs.getString("id"), rs.getString("doc_id"), rs.getString("label"),
            rs.getString("type"), rs.getInt("frequency")
        ), docId);
    }

    @Override
    public List<Node> findAdjacentNodes(String nodeId) {
        String sql = """
            SELECT id, doc_id, label, type, frequency FROM knowledge_nodes
            WHERE id IN (
                SELECT to_id FROM knowledge_edges WHERE from_id = ?
                UNION
                SELECT from_id FROM knowledge_edges WHERE to_id = ?
            )
            """;
        return jdbc.query(sql, (rs, rowNum) -> new Node(
            rs.getString("id"), rs.getString("doc_id"), rs.getString("label"),
            rs.getString("type"), rs.getInt("frequency")
        ), nodeId, nodeId);
    }

    @Override
    public void saveEdge(Edge edge) {
        String sql = """
            INSERT INTO knowledge_edges (from_id, to_id, doc_id, relation, weight)
            VALUES (?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE weight = weight + 1
            """;
        jdbc.update(sql, edge.getFromId(), edge.getToId(), edge.getDocId(), edge.getRelation(), edge.getWeight());
    }

    @Override
    public List<Edge> findEdgesByDocId(String docId) {
        String sql = "SELECT from_id, to_id, doc_id, relation, weight FROM knowledge_edges WHERE doc_id = ?";
        return jdbc.query(sql, (rs, rowNum) -> new Edge(
            rs.getString("from_id"), rs.getString("to_id"), rs.getString("doc_id"),
            rs.getString("relation"), rs.getInt("weight")
        ), docId);
    }

    @Override
    public void deleteByDocId(String docId) {
        jdbc.update("DELETE FROM knowledge_edges WHERE doc_id = ?", docId);
        jdbc.update("DELETE FROM knowledge_nodes WHERE doc_id = ?", docId);
    }
}
