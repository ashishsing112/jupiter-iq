package com.jupiteriq.app;

import android.app.*;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

/** Fill-ups with the mileage and running cost they add up to. The odometer comes from the scooter where it can. */
public class FuelActivity extends Activity {
    /** The Jupiter 125 holds about 5.1 litres, so anything far above is a typing slip. */
    private static final double MAX_LITRES = 8;
    private RideDatabase db;
    private LinearLayout summary, fills;
    private EditText litres, cost, odometer, notes;
    private CheckBox fullTank;
    private TextView odometerHint;
    private String prefilledOdometer;
    private final ZoneId zone = ZoneId.systemDefault();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        db = new RideDatabase(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        Ui.padForSystemBars(root, Ui.dp(this, 16));
        scroll.addView(root);
        root.addView(Ui.text(this, "FUEL", 25, 0));
        summary = new LinearLayout(this); summary.setOrientation(LinearLayout.VERTICAL); root.addView(summary);

        root.addView(caption("ADD A FILL-UP"));
        litres = number("Litres"); cost = number("Total cost (₹)"); odometer = number("Odometer km");
        odometerHint = Ui.text(this, "", 12, Ui.SECONDARY);
        fullTank = new CheckBox(this); fullTank.setText("Filled to a full tank");
        notes = new EditText(this); notes.setHint("Notes (optional)");
        root.addView(litres); root.addView(cost); root.addView(odometer); root.addView(odometerHint); root.addView(fullTank); root.addView(notes);
        Button save = new Button(this); save.setText("Save fill-up"); save.setOnClickListener(v -> add()); root.addView(save);

        root.addView(caption("FILL-UPS"));
        fills = new LinearLayout(this); fills.setOrientation(LinearLayout.VERTICAL); root.addView(fills);
        setContentView(scroll);
        prefillOdometer();
        refresh();
    }

    @Override protected void onDestroy() { db.close(); super.onDestroy(); }

    private void prefillOdometer() {
        double[] latest = db.latestOdometer();
        if (latest == null) {
            prefilledOdometer = null;
            odometerHint.setText("Optional. Enter the dashboard odometer; once the scooter has connected it fills itself in.");
            return;
        }
        prefilledOdometer = String.format(Locale.ROOT, "%.1f", latest[0]);
        odometer.setText(prefilledOdometer);
        long at = (long) latest[1];
        odometerHint.setText("From the scooter, " + RideHistory.dayLabel(at, System.currentTimeMillis(), zone).toLowerCase(Locale.ROOT) + " at "
                + RideHistory.clock(at, zone) + ". Change it if you have ridden since without the app.");
    }

    private void add() {
        Double[] parsed = parse(litres, cost, odometer);
        if (parsed == null) return;
        String odo = odometer.getText().toString().trim();
        db.saveFuel(null, parsed[0], parsed[1], parsed[2], fullTank.isChecked(), odo.equals(prefilledOdometer) ? "scooter" : "entered", notes.getText().toString().trim());
        litres.setText(""); cost.setText(""); notes.setText(""); fullTank.setChecked(false);
        prefillOdometer(); refresh();
        Toast.makeText(this, "Fill-up saved", Toast.LENGTH_SHORT).show();
    }

    /** {litres, cost, odometer or null}, or null after telling the user what is wrong. */
    private Double[] parse(EditText litresField, EditText costField, EditText odometerField) {
        try {
            double l = Double.parseDouble(litresField.getText().toString().trim()), c = Double.parseDouble(costField.getText().toString().trim());
            if (l <= 0 || l > MAX_LITRES) { litresField.setError("Between 0 and " + (int) MAX_LITRES + " litres: the tank holds about 5.1"); return null; }
            if (c <= 0) { costField.setError("Enter what you paid"); return null; }
            String odo = odometerField.getText().toString().trim();
            return new Double[]{l, c, odo.isEmpty() ? null : Double.parseDouble(odo)};
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Enter the litres and the cost as numbers", Toast.LENGTH_LONG).show();
            return null;
        }
    }

    private void refresh() {
        List<FuelLog.Fill> all = db.fuelFills();
        FuelLog.Summary s = FuelLog.summarise(all);
        double[] latest = db.latestOdometer();
        Double since = FuelLog.kmSinceLastReading(all, latest == null ? null : latest[0]);
        int[] scooter = db.economyAndRange(0, Long.MAX_VALUE);

        summary.removeAllViews();
        String mileage = s.kmPerLitre != null ? String.format(Locale.ROOT, "%.1f km/l", s.kmPerLitre)
                : s.roughKmPerLitre != null ? String.format(Locale.ROOT, "≈ %.0f km/l (rough)", s.roughKmPerLitre) : "not yet";
        String perKm = s.costPerKm != null ? String.format(Locale.ROOT, "₹%.2f", s.costPerKm)
                : s.roughKmPerLitre != null && s.averagePricePerLitre != null ? String.format(Locale.ROOT, "≈ ₹%.2f (rough)", s.averagePricePerLitre / s.roughKmPerLitre) : "not yet";
        Double best = s.bestKmPerLitre();
        String sinceText = since == null ? "no reading yet" : String.format(Locale.ROOT, "%.1f km", since)
                + (best == null ? "" : String.format(Locale.ROOT, "  •  ≈ %.2f L", since / best));
        Ui.statGrid(summary,
                Ui.stat(this, "MILEAGE", mileage),
                Ui.stat(this, "COST PER KM", perKm),
                Ui.stat(this, "FUEL PRICE", s.averagePricePerLitre == null ? "no fill-ups" : String.format(Locale.ROOT, "₹%.2f / L", s.averagePricePerLitre)),
                Ui.stat(this, "SINCE LAST READING", sinceText),
                Ui.stat(this, "SCOOTER'S OWN READING", scooter == null ? "not received" : scooter[0] + "\u00A0km/l  •  range\u00A0" + scooter[1] + "\u00A0km"));
        summary.addView(Ui.text(this, guidance(all, s), 13, Ui.SECONDARY));

        fills.removeAllViews();
        if (all.isEmpty()) fills.addView(Ui.text(this, "No fill-ups yet.", 14, Ui.SECONDARY));
        for (FuelLog.Fill f : all) fills.addView(row(f, s));
    }

    private String guidance(List<FuelLog.Fill> all, FuelLog.Summary s) {
        StringBuilder b = new StringBuilder();
        if (s.kmPerLitre != null) b.append("Mileage is measured from full tank to full tank: the distance between them over the litres put in. ");
        else {
            long fullWithReading = all.stream().filter(f -> f.full() && f.odometerKm != null).count();
            b.append("Mileage is measured between two full-tank fill-ups with odometer readings. ")
             .append(fullWithReading == 0 ? "Fill to a full tank next time and tick the box, then again the time after."
                     : "One so far: fill to a full tank once more and tick the box.");
            if (s.roughKmPerLitre != null) b.append(" Until then the rough figure assumes the tank is at the same level at every fill-up.");
        }
        b.append(" The scooter's own reading is its trip computer's estimate, shown for comparison.");
        for (FuelLog.Fill f : s.mismatched)
            b.append("\n\nThe odometer on ").append(RideHistory.dayLabel(f.timeMs, System.currentTimeMillis(), zone))
             .append(" doesn't line up with the full tank before it, so that fill-up isn't used. Tap it to correct the reading.");
        return b.toString();
    }

    private View row(FuelLog.Fill f, FuelLog.Summary s) {
        long now = System.currentTimeMillis();
        StringBuilder b = new StringBuilder();
        b.append(RideHistory.dayLabel(f.timeMs, now, zone)).append(", ").append(RideHistory.clock(f.timeMs, zone))
         .append(String.format(Locale.ROOT, "\n%.2f L  •  ₹%.2f  •  ₹%.2f / L", f.litres, f.cost, f.pricePerLitre()))
         .append("\n").append(f.odometerKm == null ? "Odometer not recorded" : String.format(Locale.ROOT, "Odometer %.1f km (%s)", f.odometerKm, "scooter".equals(f.odometerSource) ? "from scooter" : "entered"))
         .append("  •  ").append(f.fullTank == null ? "tank level not recorded" : f.full() ? "full tank" : "partial");
        FuelLog.Interval i = s.closedBy(f);
        if (i != null) b.append(String.format(Locale.ROOT, "\n%.1f km/l over %.0f km  •  ₹%.2f / km", i.kmPerLitre(), i.km, i.costPerKm()));
        if (f.notes != null && !f.notes.isEmpty()) b.append("\n").append(f.notes);
        TextView t = Ui.text(this, b, 14, 0);
        int pad = Ui.dp(this, 10); t.setPadding(0, pad, 0, pad);
        t.setOnClickListener(v -> edit(f));
        return t;
    }

    private void edit(FuelLog.Fill f) {
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20); box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        EditText l = number("Litres"), c = number("Total cost (₹)"), o = number("Odometer km (optional)");
        String originalOdo = f.odometerKm == null ? "" : String.format(Locale.ROOT, "%.1f", f.odometerKm);
        l.setText(String.format(Locale.ROOT, "%.2f", f.litres)); c.setText(String.format(Locale.ROOT, "%.2f", f.cost)); o.setText(originalOdo);
        CheckBox full = new CheckBox(this); full.setText("Filled to a full tank"); full.setChecked(f.full());
        EditText n = new EditText(this); n.setHint("Notes (optional)"); n.setText(f.notes == null ? "" : f.notes);
        box.addView(l); box.addView(c); box.addView(o); box.addView(full); box.addView(n);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Fill-up, " + RideHistory.dayLabel(f.timeMs, System.currentTimeMillis(), zone))
                .setView(box).setPositiveButton("Save", null).setNegativeButton("Cancel", null).setNeutralButton("Delete", null).create();
        dialog.setOnShowListener(d -> {
            // Kept open on a bad entry, so the typed values are not lost.
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                Double[] parsed = parse(l, c, o);
                if (parsed == null) return;
                String source = o.getText().toString().trim().equals(originalOdo) ? f.odometerSource : "entered";
                db.saveFuel(f.id, parsed[0], parsed[1], parsed[2], full.isChecked(), source, n.getText().toString().trim());
                dialog.dismiss(); refresh();
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Delete this fill-up?")
                    .setMessage(String.format(Locale.ROOT, "%.2f L for ₹%.2f. This cannot be undone.", f.litres, f.cost))
                    .setPositiveButton("Delete", (x, w) -> { db.deleteFuel(f.id); dialog.dismiss(); refresh(); })
                    .setNegativeButton("Keep", null).show());
        });
        dialog.show();
    }

    private TextView caption(String s) {
        TextView t = Ui.text(this, s, 11, Ui.SECONDARY); t.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 2)); return t;
    }

    private EditText number(String hint) {
        EditText e = new EditText(this); e.setHint(hint); e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL); return e;
    }
}
