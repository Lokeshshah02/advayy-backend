package com.advayy.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BackendApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private GridFsTemplate gridFsTemplate;

	@Test
	void contextLoads() {
	}

	@Test
	void signupRejectsPasswordsShorterThanEightCharacters() throws Exception {
		mockMvc.perform(post("/api/auth/signup")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "name": "Test User",
								  "email": "password-check@example.invalid",
								  "phone": "1234567890",
								  "password": "short",
								  "role": "USER"
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Password must be at least 8 characters"));
	}

	@Test
	void nearbyStoreSearchWorksWithAnExistingDatabase() throws Exception {
		mockMvc.perform(get("/api/stores/nearby")
						.param("latitude", "12.9716")
						.param("longitude", "77.5946")
						.param("radius", "5"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.success").value(true))
				.andExpect(jsonPath("$.data").isArray());
	}

	@Test
	@WithMockUser(roles = "STORE_MANAGER")
	void uploadedImageCanBeRetrievedWithoutAuthentication() throws Exception {
		byte[] imageBytes = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };
		MockMultipartFile image = new MockMultipartFile(
				"file",
				"product.jpg",
				MediaType.IMAGE_JPEG_VALUE,
				imageBytes
		);
		String fileId = null;

		try {
			MvcResult uploadResult = mockMvc.perform(multipart("/api/files").file(image))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.success").value(true))
					.andReturn();

			JsonNode response = new ObjectMapper().readTree(
					uploadResult.getResponse().getContentAsString()
			);
			String imageUrl = response.path("data").path("url").asText();
			assertTrue(imageUrl.startsWith("/api/files/"));
			fileId = imageUrl.substring("/api/files/".length());

			mockMvc.perform(get(imageUrl))
					.andExpect(status().isOk())
					.andExpect(content().contentType(MediaType.IMAGE_JPEG))
					.andExpect(content().bytes(imageBytes));
		} finally {
			if (fileId != null) {
				gridFsTemplate.delete(Query.query(Criteria.where("_id").is(new ObjectId(fileId))));
			}
		}
	}

}
