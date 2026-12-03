package com.rewardstream.rewards.repository;

import com.rewardstream.rewards.entity.RewardRuleEntity;
import com.rewardstream.rewards.rules.RewardCategory;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RewardRuleRepository extends JpaRepository<RewardRuleEntity, Long> {

    /** Rules whose window [effectiveFrom, effectiveTo) contains the given instant. */
    @Query("""
            select r from RewardRuleEntity r
            where r.effectiveFrom <= :at and (r.effectiveTo is null or r.effectiveTo > :at)
            order by r.category, r.effectiveFrom desc
            """)
    List<RewardRuleEntity> findEffectiveAt(@Param("at") Instant at);

    List<RewardRuleEntity> findByCategoryOrderByEffectiveFromAsc(RewardCategory category);
}
