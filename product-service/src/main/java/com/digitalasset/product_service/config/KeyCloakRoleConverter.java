package com.digitalasset.product_service.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
public class KeyCloakRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt source) {
        Map<String, Object> realmAccess = source.getClaim("realm_access");

        if(realmAccess == null || !realmAccess.containsKey("roles"))
            return Collections.emptyList();

        Object roles = realmAccess.get("roles");

        if(roles instanceof List<?> list) {
            return list.stream()
                    .map(roleName -> {
                        String role = roleName.toString().toUpperCase();
                        if (!role.startsWith("ROLE_")) {
                            role = "ROLE_" + role;
                        }
                        return new SimpleGrantedAuthority(role);
                    })
                    .collect(Collectors.toSet());
        }
        return Collections.emptyList();
    }

}
