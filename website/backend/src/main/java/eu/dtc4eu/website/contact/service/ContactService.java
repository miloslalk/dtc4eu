package eu.dtc4eu.website.contact.service;

import eu.dtc4eu.website.common.error.NotFoundException;
import eu.dtc4eu.website.contact.dto.ContactDtos;
import eu.dtc4eu.website.contact.entity.ContactSubmission;
import eu.dtc4eu.website.contact.repository.ContactSubmissionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContactService {

    private final ContactSubmissionRepository contactSubmissionRepository;

    /** Stores a public submission; honeypot hits succeed silently without storing anything. */
    @Transactional
    public void submit(ContactDtos.SubmitRequest request) {
        if (request.website() != null && !request.website().isBlank()) {
            return;
        }
        ContactSubmission submission = new ContactSubmission();
        submission.setName(request.name().trim());
        submission.setEmail(request.email().trim());
        submission.setSubject(request.subject() != null ? request.subject().trim() : null);
        submission.setMessage(request.message().trim());
        contactSubmissionRepository.save(submission);
    }

    /** One page of the inbox, newest first. */
    @Transactional(readOnly = true)
    public Page<ContactDtos.SubmissionDto> list(int page, int size) {
        return contactSubmissionRepository.findAllByOrderByIdDesc(PageRequest.of(page, size))
                .map(ContactDtos.SubmissionDto::of);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return contactSubmissionRepository.countByReadFalse();
    }

    @Transactional
    public void setRead(Long id, boolean read) {
        ContactSubmission submission = contactSubmissionRepository.findById(id)
                .orElseThrow(() -> NotFoundException.of("Submission", id));
        submission.setRead(read);
    }

    @Transactional
    public void delete(Long id) {
        ContactSubmission submission = contactSubmissionRepository.findById(id)
                .orElseThrow(() -> NotFoundException.of("Submission", id));
        contactSubmissionRepository.delete(submission);
    }
}
