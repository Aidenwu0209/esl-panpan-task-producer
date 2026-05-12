package com.aidenwu.eslpanpan.taskproducer.publisher;

import com.fasterxml.jackson.databind.JsonNode;

public interface CommandTaskPublisher {

    void publish(JsonNode payload);
}
