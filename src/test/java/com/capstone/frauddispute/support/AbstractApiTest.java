package com.capstone.frauddispute.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"offline", "test"})
public abstract class AbstractApiTest {

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper mapper;

    protected ResultActions post(String url, String body) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected String createCase(String body) throws Exception {
        String res = post("/api/cases", body).andReturn().getResponse().getContentAsString();
        return mapper.readTree(res).get("caseId").asText();
    }

    protected JsonNode analyze(String caseId, String mode) throws Exception {
        String res = post("/api/cases/" + caseId + "/analyze?mode=" + mode + "&force=true", "").andReturn().getResponse().getContentAsString();
        return mapper.readTree(res);
    }

    protected JsonNode get(String caseId) throws Exception {
        return mapper.readTree(mvc.perform(MockMvcRequestBuilders.get("/api/cases/" + caseId)).andReturn().getResponse().getContentAsString());
    }
}
