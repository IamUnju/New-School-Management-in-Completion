package com.schoolmanagement.communications.infrastructure.web;

import com.schoolmanagement.communications.application.dto.request.TemplateRequest;
import com.schoolmanagement.communications.application.dto.response.NotificationResponse;
import com.schoolmanagement.communications.application.dto.response.TemplateResponse;
import com.schoolmanagement.communications.application.usecase.MessagesUseCase;
import com.schoolmanagement.communications.domain.model.DeliveryStatus;
import com.schoolmanagement.shared.web.ApiResponse;
import com.schoolmanagement.shared.web.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Outbox (messages and their delivery) and message templates. */
@RestController
@RequestMapping("/api/v1/communications")
@Tag(name = "Communications")
class CommunicationsController {

    private final MessagesUseCase messages;

    CommunicationsController(MessagesUseCase messages) {
        this.messages = messages;
    }

    @GetMapping("/messages")
    @PreAuthorize("hasAuthority('COMMUNICATIONS_SEND')")
    PageResponse<NotificationResponse> messages(@RequestParam(required = false) String type,
                                                @RequestParam(required = false) DeliveryStatus status,
                                                @RequestParam(required = false) String q, Pageable pageable) {
        return messages.search(type, status, q, pageable);
    }

    @PostMapping("/recipients/{id}/retry")
    @PreAuthorize("hasAuthority('COMMUNICATIONS_SEND')")
    ApiResponse<NotificationResponse> retry(@PathVariable UUID id) {
        return ApiResponse.of(messages.retry(id));
    }

    @GetMapping("/templates")
    @PreAuthorize("hasAuthority('COMMUNICATIONS_TEMPLATE_MANAGE') or hasAuthority('COMMUNICATIONS_SEND')")
    ApiResponse<List<TemplateResponse>> templates() {
        return ApiResponse.of(messages.templates());
    }

    @PutMapping("/templates")
    @PreAuthorize("hasAuthority('COMMUNICATIONS_TEMPLATE_MANAGE')")
    ApiResponse<TemplateResponse> save(@Valid @RequestBody TemplateRequest request) {
        return ApiResponse.of(messages.saveTemplate(request));
    }

    @DeleteMapping("/templates/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('COMMUNICATIONS_TEMPLATE_MANAGE')")
    void reset(@PathVariable UUID id) {
        messages.resetTemplate(id);
    }
}
