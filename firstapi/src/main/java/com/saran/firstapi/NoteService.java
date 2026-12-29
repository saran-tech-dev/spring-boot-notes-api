package com.saran.firstapi;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class NoteService {
    private final NoteRepository noteRepository;
    private final UserRepository userRepository;

    public NoteService(NoteRepository noteRepository, UserRepository userRepository){
        this.noteRepository=noteRepository;
        this.userRepository=userRepository;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> getAllNotes(String username){
        return noteRepository.findByOwnerUsername(username)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<NoteResponse> getNoteById(Long id, String username){
        return noteRepository.findByIdAndOwnerUsername(id, username)
                .map(this::toResponse);
    }

    @Transactional
    public NoteResponse createNote(String text, String username){
        AppUser owner = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found : "+username));
        Note saved = noteRepository.save(new Note(text.trim(),owner));
        return toResponse(saved);
    }

    @Transactional
    public Optional<NoteResponse> updateNote(Long id, String newText,String username){
        return noteRepository.findByIdAndOwnerUsername(id, username)
                .map(existing ->{
                    existing.setText(newText.trim());
                    return toResponse(noteRepository.save(existing));
        });
    }

    @Transactional
    public boolean deleteNote(Long id){
        if(!noteRepository.existsById(id)){
            return false;
        }
        noteRepository.deleteById(id);
        return true;
    }

    private NoteResponse toResponse(Note note){
        return new NoteResponse(
                note.getId(),
                note.getText(),
                note.getOwner().getUsername()
        );
    }
}
