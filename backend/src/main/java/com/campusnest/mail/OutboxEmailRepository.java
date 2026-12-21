package com.campusnest.mail;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEmailRepository extends JpaRepository<OutboxEmail, Long> {

    List<OutboxEmail> findTop50ByOrderByCreatedAtDesc();

    List<OutboxEmail> findByToAddressOrderByCreatedAtDesc(String toAddress);
}
