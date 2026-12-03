package com.rewardstream.transaction.repository;

import com.rewardstream.transaction.entity.CustomerEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<CustomerEntity, String> { }
