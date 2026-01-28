package com.tyss.data.workbench.be.acoe.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class RelationshipNode {
    private String table;
    private List<TableRelationship.ColumnMapping> fkColumns;
    private List<RelationshipNode> children;
}

