package com.figai.catalog.controller;

import com.figai.catalog.service.ProductService;
import com.figai.catalog.service.DataIngestionService;
import com.figai.catalog.dto.ProductResponse;
import com.figai.catalog.service.ProjectService;
import com.figai.catalog.dto.AddItemRequest;
import com.figai.catalog.dto.CreateProjectRequest;
import com.figai.catalog.dto.ProjectResponse;
import com.figai.catalog.dto.DemoResponse;
import com.figai.catalog.dto.IngestionResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/test")
@RequiredArgsConstructor
@Tag(name = "Demo", description = "End-to-End Workflow Test")
public class DemoController {

    private static final String DEMO_FILTER_CATEGORY = "Fruits";
    private static final String DEMO_FILTER_FORM = "Powder";
    private static final String DEMO_FILTER_CERTIFICATION = "Organic";

    private final DataIngestionService dataIngestionService;
    private final ProductService productService;
    private final ProjectService projectService;

    @PostMapping("/demo")
    @Operation(summary = "Run End-to-End Demo", description = "Executes the entire workflow: ingestion, search, project creation, and submission")
    public DemoResponse runDemo() {
        log.info("Starting standard end-to-end demo workflow.");
        IngestionResult ingestionResult = dataIngestionService.ingestSeedData();
        Page<ProductResponse> browseResults = productService.searchProducts(
                null, null, null, null, null, null, null, "smoothie", "relevance", "desc", PageRequest.of(0, 5));
        Page<ProductResponse> filteredResults = productService.searchProducts(
                DEMO_FILTER_CATEGORY, DEMO_FILTER_FORM, DEMO_FILTER_CERTIFICATION, null, null, null, null, null,
                "price", "asc", PageRequest.of(0, 5, Sort.by("pricePerKg").ascending()));
        return runDemoWorkflow(
                ingestionResult,
                browseResults,
                filteredResults,
                "Ingestion: Verified seed import from data/products.json",
                "Search: Keyword discovery for smoothie ingredients",
                "Filtering: category=Fruits, form=Powder, certification=Organic");
    }

    @PostMapping("/llmdemo")
    @Operation(summary = "Run AI-powered Demo (LLM Search)", description = "Executes workflow using semantic stateless LLM extraction search")
    public DemoResponse runLlmDemo() {
        log.info("Starting AI-powered demo workflow.");
        IngestionResult ingestionResult = dataIngestionService.ingestSeedData();
        String query = "something healthy for a breakfast smoothie with deep red color";
        Page<ProductResponse> aiResults = productService.aiSearch(query, "relevance", "desc", PageRequest.of(0, 5));
        Page<ProductResponse> filteredResults = productService.searchProducts(
                null, "Powder", null, null, null, null, 25, null, "price", "asc", PageRequest.of(0, 5));
        return runDemoWorkflow(
                ingestionResult,
                aiResults,
                filteredResults,
                "Ingestion: Verified seed import from data/products.json",
                "AI Search: " + query,
                "Filtering: form=Powder, maxMoq=25");
    }

    private DemoResponse runDemoWorkflow(
            IngestionResult ingestionResult,
            Page<ProductResponse> catalogResults,
            Page<ProductResponse> filteredResults,
            String ingestionStep,
            String searchStep,
            String filterStep) {
        List<ProductResponse> productList = !filteredResults.getContent().isEmpty()
                ? filteredResults.getContent()
                : catalogResults.getContent();

        if (productList.isEmpty()) {
            throw new IllegalStateException("Demo workflow could not find any products to add to the sample project.");
        }

        // Step 4: Create a draft project
        ProjectResponse draft = projectService.createProject(CreateProjectRequest.builder()
                .name("Sample Request " + java.util.UUID.randomUUID().toString().substring(0, 8))
                .requesterName("Demo User")
                .requesterEmail("demo@figai.com")
                .build());

        // Step 5: Add an item
        ProjectResponse projectWithItems = projectService.addItem(draft.id(), AddItemRequest.builder()
                .productId(productList.get(0).id())
                .quantityKg(5)
                .note("Added via " + filterStep)
                .build());

        // Step 6: Submit project
        ProjectResponse submitted = projectService.submitProject(draft.id());

        return DemoResponse.builder()
                .step1(ingestionStep)
                .ingestionResult(ingestionResult)
                .step2(searchStep)
                .catalogResults(catalogResults)
                .step3(filterStep)
                .filteredResults(filteredResults)
                .step4("Drafting: Created new project")
                .createdDraft(draft)
                .step5("Selection: Added filtered product to project")
                .projectWithItems(projectWithItems)
                .step6("Submission: Finalized sample request")
                .submittedProject(submitted)
                .build();
    }
}
