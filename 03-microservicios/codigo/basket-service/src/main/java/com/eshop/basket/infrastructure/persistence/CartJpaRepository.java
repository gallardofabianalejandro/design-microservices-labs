package com.eshop.basket.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface CartJpaRepository extends JpaRepository<CartEntity, String> {}
