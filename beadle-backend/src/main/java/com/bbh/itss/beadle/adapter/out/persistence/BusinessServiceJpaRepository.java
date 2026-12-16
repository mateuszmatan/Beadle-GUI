package com.bbh.itss.beadle.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

interface BusinessServiceJpaRepository extends JpaRepository<BusinessServiceEntity, Long> {

    Optional<BusinessServiceEntity> findByNameIgnoreCase(String name);

    @Query("select s.id from BusinessServiceEntity s")
    List<Long> findAllIds();
}
