//package com.digitalasset.user_service.repository;
//
//import com.digitalasset.user_service.entity.User;
//import com.digitalasset.user_service.entity.UserRole;
//import com.digitalasset.user_service.entity.UserStatus;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
//import org.springframework.data.domain.Page;
//import org.springframework.data.domain.PageRequest;
//
//import java.util.List;
//import java.util.Optional;
//
//import static org.assertj.core.api.Assertions.assertThat;
//
//@DataJpaTest
//public class UserRepositoryTest {
//    @Autowired
//    private UserRepository userRepository;
//
//    @Test
//    void shouldSaveAndFindUser() {
//        User user = User.builder()
//                .id("user-1")
//                .email("a@b.com")
//                .username("user1")
//                .status(UserStatus.ACTIVE)
//                .role(UserRole.BUYER)
//                .build();
//        userRepository.save(user);
//
//        Optional<User> found = userRepository.findById("user-1");
//        assertThat(found).isPresent();
//        assertThat(found.get().getEmail()).isEqualTo("a@b.com");
//    }
//
//    @Test
//    void shouldFindByEmail() {
//        User user = User.builder()
//                .id("user-2")
//                .email("find@me.com")
//                .username("findme")
//                .status(UserStatus.ACTIVE)
//                .role(UserRole.BUYER)
//                .build();
//        userRepository.save(user);
//
//        Optional<User> result = userRepository.findByEmail("find@me.com");
//        assertThat(result).isPresent();
//    }
//
//    @Test
//    void shouldSearchUsersByKeyword() {
//        User u1 = User.builder().id("u1").email("john@doe.com").username("john").status(UserStatus.ACTIVE).role(UserRole.BUYER).build();
//        User u2 = User.builder().id("u2").email("jane@doe.com").username("jane").status(UserStatus.ACTIVE).role(UserRole.BUYER).build();
//        userRepository.saveAll(List.of(u1, u2));
//
//        Page<User> page = userRepository.searchUsers("john", PageRequest.of(0, 10));
//        assertThat(page.getContent()).hasSize(1);
//        assertThat(page.getContent().get(0).getUsername()).isEqualTo("john");
//    }
//}
