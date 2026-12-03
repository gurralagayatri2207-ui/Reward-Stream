package com.rewardstream.transaction.repository;

import com.rewardstream.transaction.entity.MerchantEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantRepository extends JpaRepository<MerchantEntity, String> { }
