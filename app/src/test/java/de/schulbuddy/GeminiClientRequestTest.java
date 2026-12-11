package de.schulbuddy;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class GeminiClientRequestTest {
    @Test
    public void questionExtractionRequestContainsOnlyOcrTextNotPhotoData() throws Exception {
        String recognizedText = "Warum regnet es?";

        JSONObject request = GeminiClient.questionExtractionRequest(recognizedText);
        JSONArray contents = request.getJSONArray("contents");
        JSONArray parts = contents.getJSONObject(0).getJSONArray("parts");

        assertEquals(1, contents.length());
        assertEquals(1, parts.length());
        assertTrue(parts.getJSONObject(0).getString("text").contains(recognizedText));
        assertFalse(parts.getJSONObject(0).has("inlineData"));
    }
}
