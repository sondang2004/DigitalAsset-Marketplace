package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.Category;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class CategoryRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private CategoryRepository categoryRepository;

    @Test
    void saveAndFindById() {
        Category category = new Category();
        category.setName("Electronics");
        Category saved = entityManager.persistAndFlush(category);

        Optional<Category> found = categoryRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Electronics");
    }

    @Test
    void findAll_ReturnsAll() {
        Category cat1 = new Category(); cat1.setName("A");
        Category cat2 = new Category(); cat2.setName("B");
        entityManager.persist(cat1);
        entityManager.persist(cat2);
        entityManager.flush();

        List<Category> all = categoryRepository.findAll();
        assertThat(all).hasSize(2);
        assertThat(all).extracting(Category::getName).containsExactlyInAnyOrder("A", "B");
    }

    @Test
    void deleteById() {
        Category category = new Category();
        category.setName("ToDelete");
        Category saved = entityManager.persistAndFlush(category);
        UUID id = saved.getId();

        categoryRepository.deleteById(id);
        entityManager.flush();

        Optional<Category> found = categoryRepository.findById(id);
        assertThat(found).isEmpty();
    }
}