package com.capstone.frauddispute.persistence;

import jakarta.persistence.*;

@Entity
@Table(name = "policy_citation")
public class PolicyCitationEntity {
    @Id
    public String citationId;
    public String recommendationId;
    public String source;
    public String section;
    public String chunkId;
    public String documentVersion;
    public Double score;
    public boolean cited;
    public String excerpt;
}
