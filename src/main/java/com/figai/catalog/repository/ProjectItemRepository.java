package com.figai.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import com.figai.catalog.entity.ProjectItem;


@Repository
public interface ProjectItemRepository extends JpaRepository<ProjectItem, Long> {
    boolean existsByProjectIdAndProductId(Long projectId, Long productId);

    Optional<ProjectItem> findByProjectIdAndProductId(Long projectId, Long productId);
}
