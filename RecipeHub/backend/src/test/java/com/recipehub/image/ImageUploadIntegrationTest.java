package com.recipehub.image;

import com.recipehub.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ImageUploadIntegrationTest extends IntegrationTest {
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R', 0, 0, 0, 1};
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};

    @Test
    void validImageIsStoredUnderGeneratedNameAndServed() throws Exception {
        TestUser u = register("Uploader");
        MvcResult res = mvc.perform(as(u, multipart("/api/v1/images")
                        .file(new MockMultipartFile("file", "../../etc/My Photo.png", "image/png", PNG))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url", matchesPattern("^/api/v1/images/[a-f0-9-]{36}\\.png$")))
                .andReturn();
        String url = read(res).get("url").asText();
        mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(PNG));
    }

    @Test
    void uploadRequiresAuthentication() throws Exception {
        mvc.perform(multipart("/api/v1/images").file(new MockMultipartFile("file", "a.png", "image/png", PNG)).with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void contentThatIsNotAnImageIsRejectedEvenWithImageMimeType() throws Exception {
        TestUser u = register("Uploader");
        mvc.perform(as(u, multipart("/api/v1/images").file(new MockMultipartFile("file", "evil.png", "image/png",
                        "<?php system($_GET['c']); ?>".getBytes(StandardCharsets.UTF_8)))))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void declaredTypeMustMatchSignature() throws Exception {
        TestUser u = register("Uploader");
        mvc.perform(as(u, multipart("/api/v1/images").file(new MockMultipartFile("file", "pic.jpg", "image/jpeg", PNG))))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.message").value(containsString("does not match")));
        mvc.perform(as(u, multipart("/api/v1/images").file(new MockMultipartFile("file", "pic.jpg", "image/jpeg", JPEG))))
                .andExpect(status().isCreated());
    }

    @Test
    void executableAndSvgFilenamesAreRejected() throws Exception {
        TestUser u = register("Uploader");
        mvc.perform(as(u, multipart("/api/v1/images").file(new MockMultipartFile("file", "photo.exe.png", "image/png", PNG))))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(as(u, multipart("/api/v1/images").file(new MockMultipartFile("file", "logo.svg", "image/svg+xml",
                "<svg onload='alert(1)'/>".getBytes(StandardCharsets.UTF_8))))).andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void oversizedAndEmptyFilesAreRejected() throws Exception {
        TestUser u = register("Uploader");
        byte[] big = new byte[5 * 1024 * 1024 + 10];
        System.arraycopy(PNG, 0, big, 0, PNG.length);
        mvc.perform(as(u, multipart("/api/v1/images").file(new MockMultipartFile("file", "big.png", "image/png", big))))
                .andExpect(status().isPayloadTooLarge());
        mvc.perform(as(u, multipart("/api/v1/images").file(new MockMultipartFile("file", "empty.png", "image/png", new byte[0]))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pathTraversalAndUnknownNamesReturn404() throws Exception {
        mvc.perform(get("/api/v1/images/..%2F..%2Fetc%2Fpasswd")).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/v1/images/application.yml")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/images/00000000-0000-0000-0000-000000000000.png")).andExpect(status().isNotFound());
    }

    @Test
    void storageRejectsNamesItDidNotGenerate() {
        assertThat(LocalImageStorage.SAFE_NAME.matcher("../x.png").matches()).isFalse();
        assertThat(LocalImageStorage.SAFE_NAME.matcher("a3bb189e-8bf9-3888-9912-ace4e6543002.png").matches()).isTrue();
        assertThat(LocalImageStorage.SAFE_NAME.matcher("a3bb189e-8bf9-3888-9912-ace4e6543002.png.exe").matches()).isFalse();
    }
}
