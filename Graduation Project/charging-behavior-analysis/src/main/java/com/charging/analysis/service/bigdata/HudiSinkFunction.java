package com.charging.analysis.service.bigdata;

import com.charging.analysis.model.ChargingEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.streaming.api.functions.sink.RichSinkFunction;

@Slf4j
public class HudiSinkFunction extends RichSinkFunction<ChargingEvent> {

    @Override
    public void invoke(ChargingEvent value, Context context) {
        String eventId = value == null ? "null" : value.getEventId();
        throw new UnsupportedOperationException(
            "HudiSinkFunction is a compile-time placeholder and must be replaced before runtime use. eventId=" + eventId
        );
    }
}
