package com.flagkit.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "console_docs")
public class ConsoleDocRow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    public String kind;
    @Column(name = "parent_key")
    public String parentKey;
    @Column(name = "owner_user")
    public Long ownerUser;
    @Column(name = "lookup_key")
    public String lookupKey;
    @Column(length = 100000)
    public String body;

    public ConsoleDocRow() {
    }
}
