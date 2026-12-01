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
    public DecoderRegistry() { decoders.add(new Jupiter5A10()); decoders.add(new Jupiter5A19()); decoders.add(new Family5A()); }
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
    private static final class Jupiter5A10 implements Decoder {
        public boolean matches(byte[] v) { return NativeTelemetry.isFrame(v, 0x10, 2); }
        public Result decode(byte[] v) {
            Map<String,Double> out=new LinkedHashMap<>();
            Double odometer=NativeTelemetry.odometerKm(v); Integer speed=NativeTelemetry.speedKmh(v);
            if (odometer != null) out.put("odometer_km", odometer);
            if (speed != null) out.put("speed_kmh", speed.doubleValue());
            return result("Jupiter5A10", "5A 10", odometer!=null?"decoded":"malformed", NativeTelemetry.VERIFIED, out);
        }
    }
    private static final class Jupiter5A19 implements Decoder {
        public boolean matches(byte[] v) { return NativeTelemetry.isFrame(v, 0x19, 2); }
        public Result decode(byte[] v) {
            Map<String,Double> out=new LinkedHashMap<>();
            Integer economy=NativeTelemetry.averageEconomyKmpl(v), range=NativeTelemetry.rangeKm(v);
            if (economy != null) out.put("average_economy_kmpl", economy.doubleValue());
            if (range != null) out.put("range_km", range.doubleValue());
            return result("Jupiter5A19", "5A 19", range!=null?"decoded":"malformed", NativeTelemetry.VERIFIED, out);
        }
    }
    private static final class Family5A implements Decoder {
        public boolean matches(byte[] v) { return v.length >= 2 && (v[0]&255)==0x5A; }
        public Result decode(byte[] v) { return result("Family5A", String.format(Locale.ROOT,"5A %02X",v[1]&255), "preserved", "unknown", Map.of()); }
    }
}
