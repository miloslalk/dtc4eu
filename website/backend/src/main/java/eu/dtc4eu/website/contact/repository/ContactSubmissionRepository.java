package eu.dtc4eu.website.contact.repository;

import eu.dtc4eu.website.contact.entity.ContactSubmission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactSubmissionRepository extends JpaRepository<ContactSubmission, Long> {

    Page<ContactSubmission> findAllByOrderByIdDesc(Pageable pageable);

    long countByReadFalse();
}
