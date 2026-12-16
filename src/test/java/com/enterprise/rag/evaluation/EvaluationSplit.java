
package com.enterprise.rag.evaluation;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum EvaluationSplit {

    @JsonProperty("regression")
    REGRESSION,

    @JsonProperty("development")
    DEVELOPMENT,

    @JsonProperty("held_out")
    HELD_OUT

}
