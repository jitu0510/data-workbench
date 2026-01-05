package com.tyss.data.workbench.be.utils;

import com.tyss.data.workbench.be.data.model.entities.Sequence;
import lombok.AllArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

import java.util.Objects;

import static org.springframework.data.mongodb.core.FindAndModifyOptions.options;

@Component
@AllArgsConstructor
public class SequenceUtil {
    private final MongoTemplate mongoTemplate;
    private static final String SEQ = "seq";
    private static final String SEQUENCE = "execution_id";

    public String generateSequence() {
        final int initValue = 10000;
        Sequence counter = getAndModifySequence();
        long seq = Objects.nonNull(counter) ? (initValue + counter.getSeq()) : initValue;
        return seq+"";
    }

    private Sequence getAndModifySequence() {
        Query query = new Query(Criteria.where(Constants.ID).is(SEQUENCE));
        Update update = new Update().inc(SEQ, 1);
        FindAndModifyOptions modifyOptions = options().returnNew(true).upsert(true);
        return mongoTemplate.findAndModify(query, update, modifyOptions, Sequence.class);
    }

}
