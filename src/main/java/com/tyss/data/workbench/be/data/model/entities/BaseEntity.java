package com.tyss.data.workbench.be.data.model.entities;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.tyss.data.workbench.be.utils.CommonUtils;
import lombok.Data;

@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class BaseEntity {

    String createdOn;
    String lastUpdatedOn;
    String createdByName;
    String createdByEmail;
    String modifiedByName;
    String modifiedByEmail;

    public void setCreateEntity(String userName,String userEmail){
        this.createdByEmail=userEmail;
        this.createdByName=userName;
        this.createdOn = CommonUtils.getCurrentTime();

    }

    public void setModifiedEntity(String userName, String userEmail){
        this.modifiedByEmail = userEmail;
        this.modifiedByName = userName;
        this.lastUpdatedOn = CommonUtils.getCurrentTime();
    }
}
