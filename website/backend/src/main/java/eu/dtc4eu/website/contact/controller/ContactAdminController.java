package eu.dtc4eu.website.contact.controller;

import eu.dtc4eu.website.contact.dto.ContactDtos;
import eu.dtc4eu.website.contact.service.ContactService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/contact-submissions")
@RequiredArgsConstructor
public class ContactAdminController {

    static final int MAX_PAGE_SIZE = 100;
    public static final String TOTAL_COUNT_HEADER = "X-Total-Count";

    private final ContactService contactService;

    @Operation(summary = "Inbox, newest first, one page at a time (total in X-Total-Count)")
    @GetMapping
    public ResponseEntity<List<ContactDtos.SubmissionDto>> list(@RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "50") int size) {
        Page<ContactDtos.SubmissionDto> result =
                contactService.list(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return ResponseEntity.ok()
                .header(TOTAL_COUNT_HEADER, String.valueOf(result.getTotalElements()))
                .body(result.getContent());
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount() {
        return Map.of("unread", contactService.unreadCount());
    }

    @PostMapping("/{id}/read")
    public void setRead(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        contactService.setRead(id, Boolean.TRUE.equals(body.get("read")));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        contactService.delete(id);
    }
}
