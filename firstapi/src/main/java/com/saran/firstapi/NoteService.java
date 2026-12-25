package com.saran.firstapi;

import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class NoteService {
    private final NoteRepository noteRepository;

    public NoteService(NoteRepository noteRepository){
        this.noteRepository=noteRepository;
    }

    public List<Note> getAllNotes(){
        return noteRepository.findAll();
    }

    public Optional<Note> getNoteById(Long id){
        return noteRepository.findById(id);
    }

    public Note createNote(String text){
        return noteRepository.save(new Note(text.trim()));
    }

    public Optional<Note> updateNote(Long id, String newText){
        return noteRepository.findById(id).map(existing ->{
            existing.setText(newText.trim());
            return noteRepository.save(existing);
        });
    }

    public boolean deleteNote(Long id){
        if(!noteRepository.existsById(id)){
            return false;
        }
        noteRepository.deleteById(id);
        return true;
    }
}
