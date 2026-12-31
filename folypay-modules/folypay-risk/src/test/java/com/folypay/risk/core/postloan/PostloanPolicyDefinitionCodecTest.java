package com.folypay.risk.core.postloan;

import com.folypay.common.core.exception.ServiceException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PostloanPolicyDefinitionCodecTest {

    private final PostloanPolicyDefinitionCodec codec = new PostloanPolicyDefinitionCodec();

    @Test
    void shouldDecodeAndCanonicalizeStructuredDefinition() {
        String input = "{\"schemaVersion\":1,\"mediumThreshold\":100,\"highThreshold\":300,"
            + "\"criticalThreshold\":600,\"overdueRiskDelta\":50,\"lostContactRisk\":650,"
            + "\"missingBehaviorScorePath\":\"manual_check\",\"reason\":\"墨西哥分期贷后预警\","
            + "\"actions\":[{\"type\":\"collection\",\"minLevel\":\"medium\",\"maxLevel\":\"critical\"},"
            + "{\"type\":\"observe\",\"eventType\":\"overdue\"}]}";

        PostloanPolicyDefinition definition = codec.decodeStrict(input);
        String encoded = codec.encode(definition);

        assertTrue(codec.isStructured(encoded));
        assertEquals(definition, codec.decodeStrict(encoded));
        assertEquals(ListOrder.ACTIONS, definition.actions().stream().map(PostloanPolicyDefinition.ActionRule::type).toList());
        assertEquals("MANUAL_CHECK", definition.missingBehaviorScorePath());
    }

    @Test
    void shouldRejectMissingUnknownIllegalThresholdAndAction() {
        assertThrows(ServiceException.class, () -> codec.decodeStrict("{}"));
        assertThrows(ServiceException.class, () -> codec.decodeStrict(valid().replace("}", ",\"unknown\":1}")));
        assertThrows(ServiceException.class, () -> codec.decodeStrict(valid().replace("\"highThreshold\":300", "\"highThreshold\":700")));
        assertThrows(ServiceException.class, () -> codec.decodeStrict(valid().replace("COLLECTION", "ANY_SQL")));
        assertFalse(codec.isStructured("{\"actions\":[\"COLLECTION\"]}"));
    }

    private String valid() {
        return "{\"schemaVersion\":1,\"mediumThreshold\":100,\"highThreshold\":300,\"criticalThreshold\":600,"
            + "\"overdueRiskDelta\":50,\"lostContactRisk\":650,\"missingBehaviorScorePath\":\"MANUAL_CHECK\","
            + "\"reason\":\"reason\",\"actions\":[{\"type\":\"COLLECTION\",\"minLevel\":\"LOW\",\"maxLevel\":\"CRITICAL\"}]}";
    }

    private static final class ListOrder {
        private static final java.util.List<String> ACTIONS = java.util.List.of("COLLECTION", "OBSERVE");
    }
}
