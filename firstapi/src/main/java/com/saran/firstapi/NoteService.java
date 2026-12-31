package com.saran.firstapi;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Service
public class NoteService {

    private static final String NOTES_CACHE_PREFIX = "notes:";
    private static final Duration CACHE_TTL = Duration.ofSeconds(60);
    private static final TypeReference<List<NoteResponse>> NOTE_LIST_TYPE =
            new TypeReference<List<NoteResponse>>() {};

    private final NoteRepository noteRepository;
    private final UserRepository userRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    public NoteService(
            NoteRepository noteRepository,
            UserRepository userRepository,
            StringRedisTemplate stringRedisTemplate,
            ObjectMapper objectMapper
    ) {
        this.noteRepository = noteRepository;
        this.userRepository = userRepository;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> getAllNotes(String username) {
        String cacheKey = cacheKeyFor(username);

        try {
            String cachedJson = stringRedisTemplate.opsForValue().get(cacheKey);
            if (cachedJson != null) {
                System.out.println("CACHE HIT -> " + cacheKey);
                return objectMapper.readValue(cachedJson, NOTE_LIST_TYPE);
            }
        } catch (Exception ex) {
            System.out.println("REDIS GET SKIPPED -> " + ex.getMessage());
        }

        System.out.println("CACHE MISS -> " + cacheKey + " (reading PostgreSQL)");
        List<NoteResponse> notes = noteRepository.findByOwnerUsername(username)
                .stream()
                .map(this::toResponse)
                .toList();

        try {
            String json = objectMapper.writeValueAsString(notes);
            stringRedisTemplate.opsForValue().set(cacheKey, json, CACHE_TTL);
        } catch (Exception ex) {
            System.out.println("REDIS SET SKIPPED -> " + ex.getMessage());
        }

        return notes;
    }

    @Transactional(readOnly = true)
    public Optional<NoteResponse> getNoteById(Long id, String username) {
        return noteRepository.findByIdAndOwnerUsername(id, username)
                .map(this::toResponse);
    }

    @Transactional
    public NoteResponse createNote(String text, String username) {
        AppUser owner = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found : " + username));
        Note saved = noteRepository.save(new Note(text.trim(), owner));
        evictNotesCache(username);
        return toResponse(saved);
    }

    @Transactional
    public Optional<NoteResponse> updateNote(Long id, String newText, String username) {
        return noteRepository.findByIdAndOwnerUsername(id, username)
                .map(existing -> {
                    existing.setText(newText.trim());
                    NoteResponse response = toResponse(noteRepository.save(existing));
                    evictNotesCache(username);
                    return response;
                });
    }

    @Transactional
    public boolean deleteNote(Long id) {
        Optional<Note> existing = noteRepository.findById(id);
        if (existing.isEmpty()) {
            return false;
        }
        String ownerUsername = existing.get().getOwner().getUsername();
        noteRepository.delete(existing.get());
        evictNotesCache(ownerUsername);
        return true;
    }

    private String cacheKeyFor(String username) {
        return NOTES_CACHE_PREFIX + username;
    }

    private void evictNotesCache(String username) {
        String cacheKey = cacheKeyFor(username);
        try {
            stringRedisTemplate.delete(cacheKey);
            System.out.println("CACHE CLEARED -> " + cacheKey);
        } catch (Exception ex) {
            System.out.println("REDIS DELETE SKIPPED -> " + ex.getMessage());
        }
    }

    private NoteResponse toResponse(Note note) {
        return new NoteResponse(
                note.getId(),
                note.getText(),
                note.getOwner().getUsername()
        );
    }
}