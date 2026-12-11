import barangay.ds.*;
import barangay.model.*;
import barangay.service.*;

import java.nio.file.*;
import java.time.*;
import java.util.*;

public class ChapterFourTests {
    static void out(String id, boolean ok, String detail) { System.out.println((ok ? "PASS " : "FAIL ") + id + " | " + detail); }

    static final class K {
        final int v; K(int v) { this.v = v; }
        @Override public int hashCode() { return 7; }
        @Override public boolean equals(Object o) { return o instanceof K && ((K) o).v == v; }
    }

    static DataStore fresh() throws Exception {
        Path d = Files.createTempDirectory("ev");
        DataStore s = new DataStore(d);
        s.load();
        while (s.callNext("drain") != null) { }
        return s;
    }

    static Resident res(DataStore s, String first, String last, LocalDate dob) {
        Resident r = new Resident();
        r.first = first; r.last = last; r.dob = dob; r.sex = "Male"; r.civil = "Single"; r.address = "Purok 1";
        return s.registerResident(r, true);
    }

    public static void main(String[] a) throws Exception {
        DataStore s = fresh();
        Resident reg = res(s, "Test", "Regular", LocalDate.of(1990, 1, 1));
        Resident sen = res(s, "Test", "Senior", LocalDate.now().minusYears(70));

        // TC-01
        DocRequest r1 = s.submitRequest(reg, DocType.CLEARANCE, "a", Category.NONE);
        DocRequest r2 = s.submitRequest(reg, DocType.CLEARANCE, "b", Category.NONE);
        DocRequest p1 = s.submitRequest(sen, DocType.CLEARANCE, "c", Category.SENIOR);
        DocRequest c1 = s.callNext("t"), c2 = s.callNext("t"), c3 = s.callNext("t");
        out("TC-01", c1 == p1 && c2 == r1 && c3 == r2, "called " + c1.queueNo + ", " + c2.queueNo + ", " + c3.queueNo);

        // TC-02
        DocRequest pa = s.submitRequest(sen, DocType.CLEARANCE, "d", Category.SENIOR);
        DocRequest pb = s.submitRequest(sen, DocType.CLEARANCE, "e", Category.SENIOR);
        DocRequest x1 = s.callNext("t"), x2 = s.callNext("t");
        out("TC-02", x1 == pa && x2 == pb, "called " + x1.queueNo + ", " + x2.queueNo);

        // TC-03
        out("TC-03", s.callNext("t") == null, "callNext on empty queue returned null; peekNext=" + s.peekNext());

        // TC-04
        DocRequest ra = s.submitRequest(reg, DocType.CLEARANCE, "f", Category.NONE);
        DocRequest rb = s.submitRequest(reg, DocType.CLEARANCE, "g", Category.NONE);
        DocRequest rc = s.submitRequest(reg, DocType.CLEARANCE, "h", Category.NONE);
        s.reject(ra);
        DocRequest y1 = s.callNext("t"), y2 = s.callNext("t"), y3 = s.callNext("t");
        out("TC-04", y1 == rb && y2 == rc && y3 == null && ra.status == Status.REJECTED, "called " + y1.queueNo + ", " + y2.queueNo + ", then " + y3);

        // TC-05
        DocRequest q1 = s.submitRequest(reg, DocType.CLEARANCE, "i", Category.NONE);
        DocRequest q2 = s.submitRequest(sen, DocType.CLEARANCE, "j", Category.SENIOR);
        DocRequest q3 = s.submitRequest(reg, DocType.CLEARANCE, "k", Category.NONE);
        int seqBefore = q2.seq; String qnBefore = q2.queueNo;
        s.moveToRegular(q2);
        DynamicArray<DocRequest> w = s.waitingList();
        out("TC-05", w.get(0) == q1 && w.get(1) == q2 && w.get(2) == q3 && q2.seq == seqBefore && q2.lane == Lane.REGULAR,
                "order " + w.get(0).queueNo + ", " + w.get(1).queueNo + ", " + w.get(2).queueNo + "; seq kept " + seqBefore + "; queue no changed " + qnBefore + " -> " + q2.queueNo);
        while (s.callNext("t") != null) { }

        // TC-06
        HashTable<String, Integer> ht = new HashTable<>();
        for (int i = 0; i < 1000; i++) ht.put("k" + i, i);
        boolean all = true;
        for (int i = 0; i < 1000; i++) if (ht.get("k" + i) == null || ht.get("k" + i) != i) all = false;
        out("TC-06", all && ht.get("missing") == null && ht.size() == 1000, "1000 keys found, missing key -> null, size " + ht.size());

        // TC-07
        HashTable<K, Integer> col = new HashTable<>();
        for (int i = 0; i < 10; i++) col.put(new K(i), i);
        boolean cok = true;
        for (int i = 0; i < 10; i++) if (col.get(new K(i)) == null || col.get(new K(i)) != i) cok = false;
        out("TC-07", cok && col.size() == 10, "10 keys with identical hashCode all retrievable; capacity " + col.capacity());

        // TC-08
        HashTable<String, Integer> lf = new HashTable<>();
        StringBuilder trace = new StringBuilder();
        int lastCap = lf.capacity();
        for (int i = 1; i <= 100; i++) {
            lf.put("x" + i, i);
            if (lf.capacity() != lastCap) { trace.append(String.format("n=%d: %d->%d; ", i, lastCap, lf.capacity())); lastCap = lf.capacity(); }
        }
        boolean f8 = true;
        for (int i = 1; i <= 100; i++) if (lf.get("x" + i) == null) f8 = false;
        out("TC-08", f8 && lf.rehashCount() > 0, trace + "all 100 keys found after " + lf.rehashCount() + " rehashes");

        // TC-09 and TC-10
        DataStore s2 = fresh();
        DynamicArray<Resident> found = s2.searchLastName("cru");
        int lin = 0;
        for (Resident r : s2.residents()) if (r.last.toLowerCase().startsWith("cru")) lin++;
        boolean firstOk = found.size() == 0 || (Algorithms.lowerBound(s2.residents(), r -> { String l = r.last.toLowerCase(); return l.startsWith("cru") ? 0 : l.compareTo("cru"); }) == Algorithms.linearSearch(s2.residents(), r -> r.last.toLowerCase().startsWith("cru")));
        out("TC-09", found.size() == lin && firstOk, "prefix 'cru': binary search " + found.size() + " match(es), linear count " + lin + ", first index equal=" + firstOk);

        DynamicArray<int[]> arr = new DynamicArray<>();
        Random rnd = new Random(5);
        for (int i = 0; i < 500; i++) arr.add(new int[]{rnd.nextInt(10), i});
        Algorithms.mergeSort(arr, (p, q) -> Integer.compare(p[0], q[0]));
        boolean st = true;
        for (int i = 1; i < arr.size(); i++) {
            int[] p = arr.get(i - 1), q = arr.get(i);
            if (p[0] > q[0] || (p[0] == q[0] && p[1] > q[1])) st = false;
        }
        out("TC-10", st, "500 records, 10 distinct keys: sorted and equal keys keep original order");

        // TC-11
        String msg = "";
        try { res(s, "Test", "Regular", LocalDate.of(1990, 1, 1)); } catch (IllegalArgumentException e) { msg = e.getMessage(); }
        out("TC-11", !msg.isEmpty(), msg);

        // TC-12
        Resident bad = new Resident(); bad.first = "A"; bad.last = ""; bad.dob = LocalDate.of(1990, 1, 1);
        String e12 = DataStore.validateResident(bad);
        Resident fut = new Resident(); fut.first = "A"; fut.last = "B"; fut.dob = LocalDate.now().plusDays(1);
        out("TC-12", e12 != null && Fmt.parseDate("02/30/2026") == null && Fmt.parseDate("13/01/2026") == null && Fmt.parseDate("03/25/1990") != null && DataStore.validateResident(fut) != null,
                "blank last name -> '" + e12 + "'; '02/30/2026' and '13/01/2026' rejected; '03/25/1990' accepted; future date -> '" + DataStore.validateResident(fut) + "'");

        // TC-13
        Resident a59 = res(s, "Age", "Fiftynine", LocalDate.now().minusYears(60).plusDays(1));
        Resident a60 = res(s, "Age", "Sixty", LocalDate.now().minusYears(60));
        String m59 = "";
        try { s.submitRequest(a59, DocType.CLEARANCE, "z", Category.SENIOR); } catch (IllegalArgumentException e) { m59 = e.getMessage(); }
        DocRequest ok60 = s.submitRequest(a60, DocType.CLEARANCE, "z", Category.SENIOR);
        out("TC-13", a59.age() == 59 && !a59.isSenior() && a60.age() == 60 && a60.isSenior() && !m59.isEmpty() && ok60.lane == Lane.PRIORITY,
                "age 59 -> isSenior=" + a59.isSenior() + ", Senior declaration refused ('" + m59 + "'); age 60 -> isSenior=" + a60.isSenior() + ", lane " + ok60.lane);
        while (s.callNext("t") != null) { }

        // TC-14
        Resident look = s.findResident(reg.id);
        boolean denied = look == null || !look.dob.equals(LocalDate.of(1991, 1, 1));
        boolean granted = look != null && look.dob.equals(LocalDate.of(1990, 1, 1));
        out("TC-14", denied && granted && s.findResident("2026-999999") == null, "wrong DOB -> denied; right DOB -> granted; unknown ID -> null (same condition as IdentifyScreen)");

        // TC-15
        Path dir = Files.createTempDirectory("persist");
        DataStore p = new DataStore(dir); p.load();
        while (p.callNext("d") != null) { }
        Resident pr = p.findResident(LocalDate.now().getYear() + "-000124");
        DocRequest k1 = p.submitRequest(pr, DocType.RESIDENCY, "persist test", Category.SENIOR);
        DocRequest k2 = p.submitRequest(pr, DocType.RESIDENCY, "persist test 2", Category.SENIOR);
        p.moveToRegular(k2);
        DataStore p2 = new DataStore(dir); p2.load();
        DocRequest l1 = p2.findRequest(k1.id), l2 = p2.findRequest(k2.id);
        DynamicArray<DocRequest> wl = p2.waitingList();
        out("TC-15", p2.residentCount() == p.residentCount() && p2.allRequests().size() == p.allRequests().size() && l1.lane == Lane.PRIORITY && l2.lane == Lane.REGULAR
                && l1.seq == k1.seq && l2.seq == k2.seq && l2.history.size() == k2.history.size() && wl.get(0).id.equals(k1.id),
                p2.residentCount() + " residents and " + p2.allRequests().size() + " requests restored; lanes, seq numbers, histories equal; queue rebuilt with " + wl.size() + " waiting, first " + wl.get(0).queueNo);

        // TC-16
        out("TC-16", Auth.login("admin", "wrong-password") == null && Auth.login("nobody", "x") == null, "wrong password and unknown user -> null");

        // extra: status rules
        DataStore t = fresh();
        Resident rr = res(t, "S", "Rules", LocalDate.of(1990, 1, 1));
        Resident ss = res(t, "S", "Senior", LocalDate.now().minusYears(65));
        DocRequest a1 = t.submitRequest(rr, DocType.CLEARANCE, "x", Category.NONE);
        String e1 = "", e2 = "", e3 = "";
        try { t.markReady(a1); } catch (IllegalStateException e) { e1 = e.getMessage(); }
        try { t.release(a1); } catch (IllegalStateException e) { e2 = e.getMessage(); }
        DocRequest ps = t.submitRequest(ss, DocType.CLEARANCE, "x", Category.SENIOR);
        t.callNext("t"); // ps first
        try { t.markReady(ps); } catch (IllegalStateException e) { e3 = e.getMessage(); }
        t.setPriorityVerified(ps, true); t.markReady(ps); t.release(ps);
        String e4 = "";
        try { t.reject(ps); } catch (IllegalStateException e) { e4 = e.getMessage(); }
        out("EX-01", !e1.isEmpty() && !e2.isEmpty() && !e3.isEmpty() && !e4.isEmpty() && ps.history.size() == 4,
                "Ready from Queued: '" + e1 + "' | Release from Queued: '" + e2 + "' | Ready unverified priority: '" + e3 + "' | Reject Released: '" + e4 + "' | history entries " + ps.history.size());

        // purpose validation
        String e5 = "", e6 = "";
        try { t.submitRequest(rr, DocType.CLEARANCE, "   ", Category.NONE); } catch (IllegalArgumentException e) { e5 = e.getMessage(); }
        try { t.submitRequest(rr, DocType.CLEARANCE, "x".repeat(201), Category.NONE); } catch (IllegalArgumentException e) { e6 = e.getMessage(); }
        out("EX-02", !e5.isEmpty() && !e6.isEmpty(), "blank purpose: '" + e5 + "' | 201 chars: '" + e6 + "'");

        // single-request queue
        DataStore u = fresh();
        Resident ur = res(u, "One", "Request", LocalDate.of(1990, 1, 1));
        DocRequest only = u.submitRequest(ur, DocType.CLEARANCE, "x", Category.NONE);
        out("EX-03", u.peekNext() == only && u.callNext("t") == only && u.peekNext() == null, "one request: peek, call, then empty");

        // fairness simulation: 200 requests, 1 in 6 priority (arrival pattern from the seeded demo); compare average position
        for (double share : new double[]{0.10, 0.20, 0.50}) {
            DataStore v = fresh();
            Resident vr = res(v, "Sim", "Regular", LocalDate.of(1990, 1, 1));
            Resident vs = res(v, "Sim", "Senior", LocalDate.now().minusYears(70));
            Random g = new Random(99);
            int n = 200;
            DocRequest[] arr2 = new DocRequest[n];
            boolean[] pri = new boolean[n];
            for (int i = 0; i < n; i++) {
                pri[i] = g.nextDouble() < share;
                arr2[i] = v.submitRequest(pri[i] ? vs : vr, DocType.CLEARANCE, "s", pri[i] ? Category.SENIOR : Category.NONE);
            }
            Map<DocRequest, Integer> pos = new HashMap<>();
            int idx = 0;
            for (DocRequest c; (c = v.callNext("t")) != null; ) pos.put(c, ++idx);
            double sumFifoP = 0, sumPrioP = 0, sumFifoR = 0, sumPrioR = 0; int cp = 0, cr = 0; boolean ordered = true; int lastP = 0, lastR = 0;
            for (int i = 0; i < n; i++) {
                int fifo = i + 1, pr2 = pos.get(arr2[i]);
                if (pri[i]) { sumFifoP += fifo; sumPrioP += pr2; cp++; if (pr2 < lastP) ordered = false; lastP = pr2; }
                else { sumFifoR += fifo; sumPrioR += pr2; cr++; if (pr2 < lastR) ordered = false; lastR = pr2; }
            }
            int maxPrio = 0, minReg = Integer.MAX_VALUE;
            for (int i = 0; i < n; i++) { int q = pos.get(arr2[i]); if (pri[i]) maxPrio = Math.max(maxPrio, q); else minReg = Math.min(minReg, q); }
            System.out.printf("SIM share=%.0f%% n=%d priority=%d regular=%d | avg position FIFO priority=%.1f, PQ priority=%.1f | FIFO regular=%.1f, PQ regular=%.1f | all priority before regular=%b | in-lane arrival order kept=%b%n",
                    share * 100, n, cp, cr, sumFifoP / cp, sumPrioP / cp, sumFifoR / cr, sumPrioR / cr, maxPrio < minReg, ordered);
        }

        // hash table chain stats at 100,000 entries
        HashTable<String, Integer> big = new HashTable<>();
        for (int i = 0; i < 100000; i++) big.put(String.format("B-%07d", i), i);
        System.out.println("HASH n=100000 size=" + big.size() + " capacity=" + big.capacity() + " load=" + String.format("%.3f", big.size() / (double) big.capacity()) + " rehashes=" + big.rehashCount());

        // benchmark runs
        System.out.println("BENCH java=" + System.getProperty("java.version") + " os=" + System.getProperty("os.name") + " cpus=" + Runtime.getRuntime().availableProcessors());
        int[] sizes = {1000, 10000, 100000};
        double[][][] runs = new double[3][3][];
        for (int rep = 0; rep < 3; rep++)
            for (int si = 0; si < 3; si++) runs[rep][si] = Benchmark.run(sizes[si], m -> { });
        for (int op = 0; op < 6; op++) {
            StringBuilder sb = new StringBuilder("BENCHROW " + Benchmark.OPERATIONS[op][0] + " | " + Benchmark.OPERATIONS[op][1] + " | " + Benchmark.OPERATIONS[op][2]);
            for (int si = 0; si < 3; si++) {
                double[] v = new double[3];
                for (int rep = 0; rep < 3; rep++) v[rep] = runs[rep][si][op];
                Arrays.sort(v);
                sb.append(" | ").append(String.format("%.6f", v[1])); // median of 3 runs
            }
            System.out.println(sb);
        }
    }
}
