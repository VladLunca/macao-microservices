package com.macao.authservice.configurations;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

@TestConfiguration(proxyBeanMethods = false)
public class TestJwtConfiguration {

    @Bean
    DynamicPropertyRegistrar testJwtKey(){
        return registry -> registry.add("auth.jwt.private-key",TestJwtConfiguration::generateKey);
    }
    private static String generateKey(){
        try{
            KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
            keyPairGenerator.initialize(2048);
            return Base64.getEncoder().encodeToString(keyPairGenerator.generateKeyPair().getPrivate().getEncoded());
        } catch (NoSuchAlgorithmException e){
            throw new IllegalStateException(e);
        }
    }

}
