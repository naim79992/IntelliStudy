package com.example.naim.workspace.model;

import com.example.naim.model.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "outbox_events")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
public class OutboxEvent extends BaseEntity {

    public enum AggregateType { DOCUMENT }
    public enum EventType { INDEX_DOCUMENT }
    public enum Status { PENDING, PROCESSING, COMPLETED, FAILED }

    @Enumerated(EnumType.STRING)
    @Column(name = "aggregate_type", nullable = false, length = 60)
    private AggregateType aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private Long aggregateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 60)
    private EventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private Status status = Status.PENDING;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private int retryCount = 0;

    @Column(name = "last_error", length = 500)
    private String lastError;
}
