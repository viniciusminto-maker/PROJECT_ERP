package com.projecterp.ponto.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.projecterp.ponto.dtos.closure.ClosureJobDTO;
import com.projecterp.ponto.dtos.ppe.StockItemDTO;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** the enums that replaced String fields keep the same JSON values the clients already read */
class JobValuesJsonTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void closureJobKeepsItsValues() {
        JsonNode n = JSON.valueToTree(
                new ClosureJobDTO("x", ClosureJobType.AUTO, 1, 2, 1, List.of(), JobStatus.ERROR, "m", 1L));
        assertEquals("auto", n.get("type").asString());
        assertEquals("error", n.get("status").asString());
        assertEquals("close", JSON.valueToTree(ClosureJobType.CLOSE).asString());
        assertEquals("running", JSON.valueToTree(JobStatus.RUNNING).asString());
        assertEquals("ok", JSON.valueToTree(JobStatus.OK).asString());
    }

    @Test
    void materialTypeKeepsTheStoredCode() {
        JsonNode n = JSON.valueToTree(new StockItemDTO(1, "C", "D", "123", 0, PpeMaterialType.TOOL, false, 3, "1: 3"));
        assertEquals("FERRAMENTA", n.get("type").asString());
        assertEquals(PpeMaterialType.UNIFORM, JSON.readValue("\"UNIFORME\"", PpeMaterialType.class));
        assertEquals(PpeMaterialType.UNIFORM, JSON.readValue("\"UNIFORM\"", PpeMaterialType.class));
        assertEquals(PpeMaterialType.PPE, JSON.readValue("\"OUTRO\"", PpeMaterialType.class));
    }
}
