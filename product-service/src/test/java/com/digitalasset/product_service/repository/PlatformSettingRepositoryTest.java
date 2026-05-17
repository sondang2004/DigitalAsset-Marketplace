package com.digitalasset.product_service.repository;

import com.digitalasset.product_service.entity.PlatformSetting;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class PlatformSettingRepositoryTest {

    @Autowired
    private PlatformSettingRepository platformSettingRepository;

    @Test
    void saveAndFindById() {

        PlatformSetting setting = PlatformSetting.builder()
                .key("commission")
                .value("15")
                .description("Commission percentage")
                .build();

        platformSettingRepository.save(setting);

        Optional<PlatformSetting> found =
                platformSettingRepository.findById("commission");

        assertThat(found).isPresent();
        assertThat(found.get().getValue()).isEqualTo("15");
        assertThat(found.get().getDescription())
                .isEqualTo("Commission percentage");
    }

    @Test
    void findAll_ReturnsAll() {

        platformSettingRepository.save(
                PlatformSetting.builder()
                        .key("a")
                        .value("1")
                        .build()
        );

        platformSettingRepository.save(
                PlatformSetting.builder()
                        .key("b")
                        .value("2")
                        .build()
        );

        List<PlatformSetting> all =
                platformSettingRepository.findAll();

        assertThat(all).hasSize(2);

        assertThat(all)
                .extracting(PlatformSetting::getKey)
                .containsExactlyInAnyOrder("a", "b");
    }

    @Test
    void deleteById() {

        PlatformSetting setting = PlatformSetting.builder()
                .key("temp")
                .value("x")
                .build();

        platformSettingRepository.save(setting);

        platformSettingRepository.deleteById("temp");

        Optional<PlatformSetting> found =
                platformSettingRepository.findById("temp");

        assertThat(found).isEmpty();
    }
}