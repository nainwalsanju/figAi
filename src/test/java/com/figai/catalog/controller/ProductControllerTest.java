package com.figai.catalog.controller;

import com.figai.catalog.dto.ProductResponse;
import com.figai.catalog.service.AiSearchService;
import com.figai.catalog.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private ProductService productService;

        @MockitoBean
        private AiSearchService aiSearchService;

        @Test
        void search_ShouldReturnPagedProducts() throws Exception {
                ProductResponse mockProduct = ProductResponse.builder()
                                .id(1L)
                                .itemId("ING-001")
                                .listing("Test Product")
                                .category("Test Category")
                                .build();
                Page<ProductResponse> page = new PageImpl<>(List.of(mockProduct), PageRequest.of(0, 10), 1);

                when(productService.searchProducts(any(), any(), any(), any(), any(), any(), any(), any(), any(),
                                any(), any()))
                                .thenReturn(page);

                mockMvc.perform(get("/api/v1/products")
                                .param("page", "0")
                                .param("size", "10"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].itemId").value("ING-001"))
                                .andExpect(jsonPath("$.content[0].listing").value("Test Product"))
                                .andExpect(jsonPath("$.page.totalElements").value(1));

                verify(productService).searchProducts(isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                                isNull(), isNull(), isNull(), isNull(), any());
        }

        @Test
        void aiSearch_ShouldReturnPagedProducts() throws Exception {
                ProductResponse mockProduct = ProductResponse.builder()
                                .id(2L)
                                .itemId("ING-002")
                                .listing("AI Match Product")
                                .build();
                Page<ProductResponse> page = new PageImpl<>(List.of(mockProduct), PageRequest.of(0, 5), 1);

                when(productService.aiSearch(any(), any(), any(), any())).thenReturn(page);

                mockMvc.perform(get("/api/v1/products/ai-search")
                                .param("q", "healthy test")
                                .param("sortBy", "relevance")
                                .param("sortDir", "desc")
                                .param("page", "0")
                                .param("size", "5"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content[0].itemId").value("ING-002"))
                                .andExpect(jsonPath("$.content[0].listing").value("AI Match Product"));

                verify(productService).aiSearch(eq("healthy test"), eq("relevance"), eq("desc"), any());
        }
}
