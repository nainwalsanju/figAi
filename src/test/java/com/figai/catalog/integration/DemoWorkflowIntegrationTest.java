package com.figai.catalog.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end integration test that spins up a real Tomcat server on a random
 * port.
 *
 * <p>
 * Requires:
 * <ul>
 * <li>A running H2 in-memory database (configured via the {@code test}
 * profile)</li>
 * <li>Write access to {@code java.io.tmpdir} so Tomcat can create its working
 * directory.
 * On macOS the default tmpdir under {@code /var/folders} may be sandboxed; the
 * {@code CATALINA_TMPDIR} property below redirects it to the project's own
 * {@code target/} folder which is always writable by the build process.</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        // Redirect Tomcat's temp dir away from /var/folders (sandboxed on macOS)
        "server.tomcat.basedir=target/tomcat-test"
})
@ActiveProfiles("test")
class DemoWorkflowIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void testEndToEndDemoWorkflow() {
        // Use String response type: Page<T> is an interface and cannot be deserialized
        // by Jackson
        ResponseEntity<String> responseEntity = restTemplate.postForEntity(
                "/api/v1/test/demo", null, String.class);

        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        String body = responseEntity.getBody();
        assertThat(body).isNotNull();

        // Step 1: Ingestion explicitly runs within the demo request
        assertThat(body).contains("Ingestion");
        assertThat(body).contains("catalogSize");

        // Step 2: Search results are returned
        assertThat(body).contains("Search");

        // Step 3: Filtered results are returned
        assertThat(body).contains("Filtering");
        assertThat(body).contains("filteredResults");

        // Step 4: Project created in DRAFT status
        assertThat(body).contains("Drafting");
        assertThat(body).contains("DRAFT");

        // Step 5: Item added
        assertThat(body).contains("Selection");

        // Step 6: Project submitted
        assertThat(body).contains("Submission");
        assertThat(body).contains("SUBMITTED");
    }
}
