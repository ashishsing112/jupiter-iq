package com.jupiteriq.app;

import android.os.Handler;
import android.os.HandlerThread;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** Serial background writer. Android's Handler queue preserves every accepted callback in order. */
public final class BleCaptureRecorder {
    private final RideDatabase db;
    private final HandlerThread thread = new HandlerThread("JupiterBleCapture");
    private final Handler writer;
    private final AtomicLong accepted = new AtomicLong();

    public BleCaptureRecorder(RideDatabase db) { this.db = db; thread.start(); writer = new Handler(thread.getLooper()); }
    public void sessionStart(String id, long wallMs, long elapsedNanos, String address, String mode) {
        accepted.incrementAndGet(); writer.post(() -> db.startBleSession(id, wallMs, elapsedNanos, address, mode));
    }
    public void sessionEnd(String id, long wallMs, long elapsedNanos, String reason) {
        accepted.incrementAndGet(); writer.post(() -> db.endBleSession(id, wallMs, elapsedNanos, reason));
    }
    public void event(String sessionId, long wallMs, long elapsedNanos, String type, String detail, Integer status) {
        accepted.incrementAndGet(); writer.post(() -> db.addBleEvent(sessionId, wallMs, elapsedNanos, type, detail, status));
    }
    public void gatt(String sessionId, String kind, String serviceUuid, String characteristicUuid,
                     String descriptorUuid, Integer properties, Integer permissions) {
        accepted.incrementAndGet(); writer.post(() -> db.addGattItem(sessionId, kind, serviceUuid, characteristicUuid,
                descriptorUuid, properties, permissions));
    }
    public void packet(RawBlePacket packet) {
        accepted.incrementAndGet(); writer.post(() -> db.addRawBlePacket(packet));
    }
    public long acceptedCount() { return accepted.get(); }
    public void flushAndStop() {
        CountDownLatch latch = new CountDownLatch(1); writer.post(latch::countDown);
        try { latch.await(5, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        thread.quitSafely();
        try { thread.join(5_000L); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
