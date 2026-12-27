package com.schoolmanagement.core.application.usecase;

import com.schoolmanagement.core.application.dto.request.StreamRequest;
import com.schoolmanagement.core.application.dto.response.StreamResponse;
import com.schoolmanagement.core.application.mapper.CoreMapper;
import com.schoolmanagement.core.domain.model.Stream;
import com.schoolmanagement.core.domain.repository.StreamRepository;
import com.schoolmanagement.shared.domain.BusinessRuleViolationException;
import com.schoolmanagement.shared.domain.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ManageStreamsUseCase {

    private final StreamRepository streams;
    private final CoreMapper mapper;

    public ManageStreamsUseCase(StreamRepository streams, CoreMapper mapper) {
        this.streams = streams;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<StreamResponse> list() {
        return streams.findAllByOrderByCodeAsc().stream().map(mapper::toResponse).toList();
    }

    @Transactional
    public StreamResponse create(StreamRequest request) {
        Stream stream = new Stream(request.name(), request.code());
        if (streams.existsByCode(stream.getCode())) {
            throw new BusinessRuleViolationException("STREAM_EXISTS", "A stream with code " + stream.getCode() + " exists.");
        }
        return mapper.toResponse(streams.save(stream));
    }

    @Transactional
    public StreamResponse update(UUID streamId, StreamRequest request) {
        Stream stream = streams.findById(streamId).orElseThrow(() -> new ResourceNotFoundException("Stream", streamId));
        stream.update(request.name(), request.code());
        if (streams.existsByCodeAndIdNot(stream.getCode(), streamId)) {
            throw new BusinessRuleViolationException("STREAM_EXISTS", "A stream with code " + stream.getCode() + " exists.");
        }
        return mapper.toResponse(stream);
    }

    /** Fails with 409 if classes still use the stream (foreign key). */
    @Transactional
    public void delete(UUID streamId) {
        Stream stream = streams.findById(streamId).orElseThrow(() -> new ResourceNotFoundException("Stream", streamId));
        streams.delete(stream);
        streams.flush();
    }
}
