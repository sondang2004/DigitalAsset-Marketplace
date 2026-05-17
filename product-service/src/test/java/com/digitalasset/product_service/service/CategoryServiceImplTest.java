package com.digitalasset.product_service.service;

import com.digitalasset.product_service.dto.request.CategoryRequest;
import com.digitalasset.product_service.dto.response.CategoryResponse;
import com.digitalasset.product_service.entity.Category;
import com.digitalasset.product_service.exception.AppException;
import com.digitalasset.product_service.exception.ErrorCode;
import com.digitalasset.product_service.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CategoryServiceImplTest {
    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private CategoryServiceImpl categoryService;

    @Test
    void getAllCategories_ShouldReturnList() {

        Category category = Category.builder()
                .id(UUID.randomUUID())
                .name("Design")
                .build();

        when(categoryRepository.findAll())
                .thenReturn(List.of(category));

        List<CategoryResponse> result = categoryService.getAllCategories();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Design");

        verify(categoryRepository).findAll();
    }

    @Test
    void getCategoryById_WhenExists_ShouldReturnCategory() {

        UUID id = UUID.randomUUID();

        Category category = Category.builder()
                .id(id)
                .name("UI Kit")
                .build();

        when(categoryRepository.findById(id))
                .thenReturn(Optional.of(category));

        CategoryResponse result = categoryService.getCategoryById(id);

        assertThat(result.getId()).isEqualTo(id);
        assertThat(result.getName()).isEqualTo("UI Kit");
    }

    @Test
    void getCategoryById_WhenNotFound_ShouldThrowException() {

        UUID id = UUID.randomUUID();

        when(categoryRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.getCategoryById(id))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CATEGORY_NOT_FOUND);
    }

    @Test
    void createCategory_ShouldCreateSuccessfully() {

        CategoryRequest request = new CategoryRequest();
        request.setName("Fonts");

        Category saved = Category.builder()
                .id(UUID.randomUUID())
                .name("Fonts")
                .build();

        when(categoryRepository.save(any(Category.class)))
                .thenReturn(saved);

        CategoryResponse result = categoryService.createCategory(request);

        assertThat(result.getName()).isEqualTo("Fonts");

        verify(categoryRepository).save(any(Category.class));
    }

    @Test
    void createCategory_WithParent_ShouldCreateSuccessfully() {

        UUID parentId = UUID.randomUUID();

        CategoryRequest request = new CategoryRequest();
        request.setName("Icons");
        request.setParentId(parentId);

        Category parent = Category.builder()
                .id(parentId)
                .name("Design")
                .build();

        Category saved = Category.builder()
                .id(UUID.randomUUID())
                .name("Icons")
                .parent(parent)
                .build();

        when(categoryRepository.findById(parentId))
                .thenReturn(Optional.of(parent));

        when(categoryRepository.save(any(Category.class)))
                .thenReturn(saved);

        CategoryResponse result = categoryService.createCategory(request);

        assertThat(result.getName()).isEqualTo("Icons");

        verify(categoryRepository).findById(parentId);
        verify(categoryRepository).save(any(Category.class));
    }

    @Test
    void updateCategory_ShouldUpdateSuccessfully() {

        UUID id = UUID.randomUUID();

        Category existing = Category.builder()
                .id(id)
                .name("Old")
                .build();

        CategoryRequest request = new CategoryRequest();
        request.setName("New");

        when(categoryRepository.findById(id))
                .thenReturn(Optional.of(existing));

        when(categoryRepository.save(existing))
                .thenReturn(existing);

        CategoryResponse result = categoryService.updateCategory(id, request);

        assertThat(result.getName()).isEqualTo("New");

        verify(categoryRepository).save(existing);
    }

    @Test
    void updateCategory_WhenSelfParent_ShouldThrowException() {

        UUID id = UUID.randomUUID();

        Category existing = Category.builder()
                .id(id)
                .name("Design")
                .build();

        CategoryRequest request = new CategoryRequest();
        request.setName("Design");
        request.setParentId(id);

        when(categoryRepository.findById(id))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> categoryService.updateCategory(id, request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.INVALID_PRODUCT_STATE);
    }

    @Test
    void deleteCategory_ShouldDeleteSuccessfully() {

        UUID id = UUID.randomUUID();

        Category category = Category.builder()
                .id(id)
                .name("Design")
                .build();

        when(categoryRepository.findById(id))
                .thenReturn(Optional.of(category));

        doNothing().when(categoryRepository).delete(category);

        categoryService.deleteCategory(id);

        verify(categoryRepository).delete(category);
    }

    @Test
    void deleteCategory_WhenNotFound_ShouldThrowException() {

        UUID id = UUID.randomUUID();

        when(categoryRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.deleteCategory(id))
                .isInstanceOf(AppException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.CATEGORY_NOT_FOUND);
    }
}
