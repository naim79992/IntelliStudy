package com.example.naim.ai;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Primary
@Component
public class MeteredLlmGateway implements LlmGateway {

    private final LlmGateway delegate;
    private final MeterRegistry meterRegistry;

    public MeteredLlmGateway(@Qualifier("geminiLlmGateway") LlmGateway delegate, MeterRegistry meterRegistry) {
        this.delegate = delegate;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public String generateText(String prompt) {
        long start = System.nanoTime();
        try {
            String result = delegate.generateText(prompt);
            record("generate", "success", start);
            return result;
        } catch (RuntimeException e) {
            record("generate", "error", start);
            throw e;
        }
    }

    @Override
    public float[] embed(String text) {
        long start = System.nanoTime();
        float[] vec = delegate.embed(text);
        record("embed", vec.length > 0 ? "success" : "empty", start);
        return vec;
    }

    private void record(String op, String status, long startNanos) {
        meterRegistry.counter("intellistudy.llm.calls", "operation", op, "status", status).increment();
        Timer.builder("intellistudy.llm.latency")
            .tag("operation", op)
            .register(meterRegistry)
            .record(System.nanoTime() - startNanos, TimeUnit.NANOSECONDS);
    }
}
