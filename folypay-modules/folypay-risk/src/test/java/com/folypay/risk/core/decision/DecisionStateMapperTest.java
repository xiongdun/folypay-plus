package com.folypay.risk.core.decision;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 处理状态、风险结果与最终标记组合契约。
 */
@DisplayName("风险决策双状态映射")
class DecisionStateMapperTest {

    private final DecisionStateMapper mapper = new DecisionStateMapper();

    static Stream<Arguments> outcomes() {
        return Stream.of(
            Arguments.of(DecisionOutcome.PASS, "SUCCESS", "PASS", "Y"),
            Arguments.of(DecisionOutcome.REJECT, "SUCCESS", "REJECT", "Y"),
            Arguments.of(DecisionOutcome.MANUAL, "SUCCESS", "MANUAL", "N"),
            Arguments.of(DecisionOutcome.SUPPLEMENT, "SUCCESS", "SUPPLEMENT", "N"),
            Arguments.of(DecisionOutcome.WAITING_DATA, "WAITING_DATA", null, "N"),
            Arguments.of(DecisionOutcome.FAIL, "FAIL", null, "N")
        );
    }

    @ParameterizedTest(name = "{0} -> process={1}, result={2}, final={3}")
    @MethodSource("outcomes")
    void shouldMapAllOutcomes(DecisionOutcome outcome, String processStatus, String riskResult, String finalFlag) {
        DecisionState state = mapper.map(outcome);
        assertEquals(processStatus, state.processStatus());
        assertEquals(riskResult, state.riskResult());
        assertEquals(finalFlag, state.finalFlag());
    }
}
