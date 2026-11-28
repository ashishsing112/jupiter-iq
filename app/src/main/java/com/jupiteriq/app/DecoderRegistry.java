package com.jupiteriq.app;

import java.util.*;

/** Evidence-labelled decoder registry. Unknown and malformed payloads remain first-class results. */
public final class DecoderRegistry {
    public static final class Result {
        public final String decoder, version, frameType, status, confidence;
        public final Map<String, Double> numeric;
        Result(String decoder, String version, String frameType, String status, String confidence, Map<String, Double> numeric) {
            this.decoder=decoder; this.version=version; this.frameType=frameType; this.status=status; this.confidence=confidence;
            this.numeric=Collections.unmodifiableMap(new LinkedHashMap<>(numeric));
        }
    }
    public interface Decoder { boolean matches(byte[] value); Result decode(byte[] value); }
    private final List<Decoder> decoders = new ArrayList<>();
    public DecoderRegistry() { decoders.add(new Candidate5A10()); decoders.add(new Family5A()); }
    public Result decode(byte[] value) {
        if (value == null || value.length == 0) return result("none", "empty", "malformed", "none", Map.of());
        for (Decoder decoder : decoders) if (decoder.matches(value)) {
            try { return decoder.decode(value.clone()); }
            catch (RuntimeException e) { return result(decoder.getClass().getSimpleName(), "decode_error", "error", "none", Map.of()); }
        }
        return result("none", "unknown", "unmatched", "none", Map.of());
    }
    private static Result result(String decoder, String frame, String status, String confidence, Map<String, Double> values) {
        return new Result(decoder, RawBlePacket.DECODER_VERSION, frame, status, confidence, values);
    }
    private static final class Candidate5A10 implements Decoder {
        public boolean matches(byte[] v) { return v.length >= 2 && (v[0]&255)==0x5A && (v[1]&255)==0x10; }
        public Result decode(byte[] v) {
            Map<String,Double> out=new LinkedHashMap<>();
            if (v.length >= 6) out.put("candidate_odometer_km", (((v[4]&255)<<8)|(v[5]&255))/10.0);
            return result("Candidate5A10", "5A 10", v.length>=6?"candidate":"malformed", "provisional", out);
        }
    }
    private static final class Family5A implements Decoder {
        public boolean matches(byte[] v) { return v.length >= 2 && (v[0]&255)==0x5A; }
        public Result decode(byte[] v) { return result("Family5A", String.format(Locale.ROOT,"5A %02X",v[1]&255), "preserved", "unknown", Map.of()); }
    }
}
