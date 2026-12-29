package com.saran.firstapi;

import jakarta.persistence.*;

@Entity
@Table(name="notes")
public class Note {
    @Id@GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable=false)
    private String text;

    @ManyToOne(fetch=FetchType.LAZY , optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser owner;

    protected Note(){

    }

    public Note(String text, AppUser owner){
        this.text=text;
        this.owner = owner;
    }

    public Long getId(){
        return id;
    }

    public String getText(){
        return text;
    }

    public void setText(String text){
        this.text = text;
    }

    public AppUser getOwner(){
        return owner;
    }
}
