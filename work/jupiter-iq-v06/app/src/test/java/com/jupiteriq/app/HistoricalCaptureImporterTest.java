package com.jupiteriq.app;

import static org.junit.Assert.*;
import org.junit.Test;

public class HistoricalCaptureImporterTest {
    @Test public void parsesActualV05CsvShape(){HistoricalCaptureImporter.Row row=HistoricalCaptureImporter.parseLine("\"2026-11-27T13:02:03Z\",\"RX\",\"00005354-0000-1000-8000-00805f9b34fb\",\"5A106401\",\"candidate 5A 10\"");assertEquals("RX",row.event);assertEquals("5A106401",row.hex);assertEquals(1795784523000L,row.timestampMs);}
    @Test public void supportsQuotedCommasAndEscapedQuotes(){HistoricalCaptureImporter.Row row=HistoricalCaptureImporter.parseLine("1,REFERENCE,,,\"odo 1, note \"\"seen\"\"\"");assertEquals("odo 1, note \"seen\"",row.detail);}
    @Test(expected=IllegalArgumentException.class) public void rejectsMalformedHex(){HistoricalCaptureImporter.decodeHex("5A1");}
}
