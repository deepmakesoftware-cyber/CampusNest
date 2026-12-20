package com.campusnest.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import com.campusnest.geocoding.Geocoder;

/** Replaces services that would reach the internet, so tests never depend on the network. */
@TestConfiguration(proxyBeanMethods = false)
public class FakeServicesConfiguration {

    @Bean
    @Primary
    FakeGeocoder fakeGeocoder() {
        return new FakeGeocoder();
    }
}
