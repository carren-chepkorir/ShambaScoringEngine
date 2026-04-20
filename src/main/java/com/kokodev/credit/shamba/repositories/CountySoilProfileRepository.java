package com.kokodev.credit.shamba.repositories;

import com.kokodev.credit.shamba.entities.CountySoilProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CountySoilProfileRepository extends JpaRepository<CountySoilProfile, Long> {

    // Matches the LOWER(county) = LOWER(?) pattern in SoilHealthTool
    Optional<CountySoilProfile> findByCountyIgnoreCase(String county);

    // Useful for admin: get all high-risk counties
    List<CountySoilProfile> findByAcidityRisk(String acidityRisk);

    // Check existence before inserting to avoid duplicates
    boolean existsByCountyIgnoreCase(String county);
}
