package com.capstone.frauddispute.agent;

import com.capstone.frauddispute.domain.ProcessorMode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ProcessorRegistry {

    private final Map<ProcessorMode, FraudCaseProcessor> processors = new EnumMap<>(ProcessorMode.class);

    public ProcessorRegistry(List<FraudCaseProcessor> list) {
        list.forEach(p -> processors.put(p.mode(), p));
    }

    public FraudCaseProcessor get(ProcessorMode mode) {
        FraudCaseProcessor p = processors.get(mode);
        if (p == null) {
            throw new IllegalArgumentException("No processor registered for mode " + mode.value());
        }
        return p;
    }
}
