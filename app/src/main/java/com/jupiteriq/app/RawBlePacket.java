package com.jupiteriq.app;

import java.util.Locale;

/** Immutable application-visible BLE payload. Capture precedes every decoder. */
public final class RawBlePacket {
    public static final String DECODER_VERSION = "foundation-1";
    public final String sessionId, direction, eventType, serviceUuid, characteristicUuid,
            descriptorUuid, operationId;
    public final long sequence, timestampMs, elapsedNanos;
    public final Integer callbackStatus;
    private final byte[] payload;

    public RawBlePacket(String sessionId, long sequence, long timestampMs, long elapsedNanos,
                        String direction, String eventType, String serviceUuid,
                        String characteristicUuid, String descriptorUuid, byte[] payload,
                        Integer callbackStatus, String operationId) {
        this.sessionId = sessionId; this.sequence = sequence; this.timestampMs = timestampMs;
        this.elapsedNanos = elapsedNanos; this.direction = direction; this.eventType = eventType;
        this.serviceUuid = serviceUuid; this.characteristicUuid = characteristicUuid;
        this.descriptorUuid = descriptorUuid; this.payload = payload == null ? new byte[0] : payload.clone();
        this.callbackStatus = callbackStatus; this.operationId = operationId;
    }

    public byte[] payload() { return payload.clone(); }
    public int length() { return payload.length; }
    public String hex() { return hex(payload); }
    public String frameKey() {
        if (payload.length == 0) return "empty";
        if (payload.length == 1) return String.format(Locale.ROOT, "%02X", payload[0] & 255);
        return String.format(Locale.ROOT, "%02X %02X", payload[0] & 255, payload[1] & 255);
    }
    public static String hex(byte[] value) {
        StringBuilder b = new StringBuilder(value.length * 2);
        for (byte x : value) b.append(String.format(Locale.ROOT, "%02X", x & 255));
        return b.toString();
    }
}
