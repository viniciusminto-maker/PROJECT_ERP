package com.projecterp.ponto.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class PpeMaterialTypeTest {
    @Test
    void theWireValueIsTheStoredCode() {
        assertEquals("EPI", PpeMaterialType.PPE.api());
        assertEquals("UNIFORME", PpeMaterialType.UNIFORM.api());
        assertEquals("FERRAMENTA", PpeMaterialType.TOOL.stored());
        assertEquals("MATERIAL", PpeMaterialType.MATERIAL.stored());
    }

    @Test
    void acceptsCodesAndEnglishNamesAndNeverRefuses() {
        assertEquals(PpeMaterialType.UNIFORM, PpeMaterialType.fromApi("UNIFORME"));
        assertEquals(PpeMaterialType.UNIFORM, PpeMaterialType.fromApi("UNIFORM"));
        assertEquals(PpeMaterialType.TOOL, PpeMaterialType.fromApi("FERRAMENTA"));
        assertEquals(PpeMaterialType.PPE, PpeMaterialType.fromApi("QUALQUER"));
        assertNull(PpeMaterialType.fromApi(null));
    }

    @Test
    void storedValues() {
        assertEquals(PpeMaterialType.UNIFORM, PpeMaterialType.fromStored("UNIFORME"));
        assertEquals(PpeMaterialType.PPE, PpeMaterialType.fromStored(null));
        assertEquals("EPI", PpeMaterialType.storedOf(null));
        assertEquals("FERRAMENTA", PpeMaterialType.storedOf(PpeMaterialType.TOOL));
    }

    @Test
    void storedValueLookups() {
        assertEquals(DocumentValues.Source.CLOSURE, StoredValue.ofStored(DocumentValues.Source.class, "fechamento"));
        assertEquals(DocumentValues.Source.CLOSURE, StoredValue.ofApi(DocumentValues.Source.class, "closure"));
        assertNull(StoredValue.ofApi(DocumentValues.Source.class, "fechamento"));
        assertNull(StoredValue.ofStored(DocumentValues.Source.class, null));
        assertEquals("closure", DocumentValues.Source.apiOf("fechamento"));
        assertEquals("outra", DocumentValues.Source.apiOf("outra"));
        assertNull(DocumentValues.Source.storedOf("outra"));
        assertEquals("pending", DocumentValues.Status.apiOf("x"));
        assertEquals("end", DocumentValues.HtmlPosition.apiOf("x"));
        assertNull(DocumentValues.HtmlPosition.apiOf(null));
    }
}
