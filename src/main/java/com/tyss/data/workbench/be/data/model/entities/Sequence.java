package com.tyss.data.workbench.be.data.model.entities;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
@Document(value = "sequences")
@Data
public class Sequence {
    @Id
    private String _id;
    private long seq;
}