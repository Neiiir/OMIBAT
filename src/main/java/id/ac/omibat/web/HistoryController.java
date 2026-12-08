package id.ac.omibat.web;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import static id.ac.omibat.web.SessionSupport.logged;
import static id.ac.omibat.web.SessionSupport.nik;
import static id.ac.omibat.web.SessionSupport.role;
import jakarta.servlet.http.HttpSession;

@Controller
public class HistoryController {
  private final JdbcTemplate db;

  public HistoryController(JdbcTemplate db) { this.db = db; }

  @GetMapping("/riwayat")
  public String history(HttpSession session, Model model,
      @RequestParam(required = false) String bulan) {
    if (!logged(session)) return "redirect:/login";
    YearMonth selectedMonth = YearMonth.now();
    if (bulan != null) {
      try {
        selectedMonth = YearMonth.parse(bulan);
      } catch (DateTimeException exception) {
        model.addAttribute("calendarError", "Bulan tidak valid. Menampilkan bulan saat ini.");
      }
    }

    LocalDate monthStart = selectedMonth.atDay(1);
    LocalDate monthEnd = selectedMonth.plusMonths(1).atDay(1);
    List<Map<String, Object>> calendarRows;
    int scheduledMedicineCount;
    int dueMedicineCount;
    if ("ORANG_TUA".equals(role(session))) {
      model.addAttribute("rows", db.queryForList("""
        SELECT r.tgl_log,r.jam_konfirmasi,r.status_kepatuhan,ob.nama_obat,j.dosis
        FROM riwayat_kepatuhan r JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        JOIN master_obat ob ON ob.id_obat=j.id_obat
        WHERE j.nik_ortu=? ORDER BY r.tgl_log DESC,r.jam_konfirmasi DESC
        """, nik(session)));
      calendarRows = db.queryForList("""
        SELECT r.tgl_log AS tanggal,
               COUNT(DISTINCT r.id_jadwal) FILTER (WHERE r.status_kepatuhan='SELESAI') AS selesai
        FROM riwayat_kepatuhan r
        JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        WHERE j.nik_ortu=? AND r.tgl_log>=? AND r.tgl_log<?
        GROUP BY r.tgl_log
        """, nik(session), monthStart, monthEnd);
      scheduledMedicineCount = db.queryForObject(
        "SELECT COUNT(*) FROM jadwal_obat WHERE nik_ortu=?",
        Integer.class, nik(session));
      dueMedicineCount = db.queryForObject(
        "SELECT COUNT(*) FROM jadwal_obat WHERE nik_ortu=? AND jam_jadwal<=CURRENT_TIME",
        Integer.class, nik(session));
    } else {
      List<Map<String, Object>> parents = db.queryForList("""
        SELECT o.nik_ortu,o.nama_ortu
        FROM hubungan_keluarga h JOIN orang_tua o ON o.nik_ortu=h.nik_ortu
        WHERE h.nik_anak=? ORDER BY o.nama_ortu
        """, nik(session));
      List<Map<String, Object>> caregiverRows = db.queryForList("""
        SELECT j.nik_ortu,r.tgl_log,r.jam_konfirmasi,r.status_kepatuhan,ob.nama_obat,j.dosis
        FROM riwayat_kepatuhan r JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        JOIN master_obat ob ON ob.id_obat=j.id_obat
        JOIN hubungan_keluarga h ON h.nik_ortu=j.nik_ortu
        WHERE h.nik_anak=?
        ORDER BY j.nik_ortu,r.tgl_log DESC,r.jam_konfirmasi DESC
        """, nik(session));
      Map<String, List<Map<String, Object>>> rowsByParent = new HashMap<>();
      for (Map<String, Object> row : caregiverRows) {
        String parentNik = (String) row.get("nik_ortu");
        rowsByParent.computeIfAbsent(parentNik, key -> new ArrayList<>()).add(row);
      }
      List<Map<String, Object>> parentHistories = new ArrayList<>();
      for (Map<String, Object> parent : parents) {
        Map<String, Object> history = new LinkedHashMap<>(parent);
        String parentNik = (String) parent.get("nik_ortu");
        history.put("rows", rowsByParent.getOrDefault(parentNik, List.of()));
        parentHistories.add(history);
      }
      model.addAttribute("parentHistories", parentHistories);
      calendarRows = db.queryForList("""
        SELECT r.tgl_log AS tanggal,
               COUNT(DISTINCT r.id_jadwal) FILTER (WHERE r.status_kepatuhan='SELESAI') AS selesai
        FROM riwayat_kepatuhan r
        JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        WHERE EXISTS (
          SELECT 1 FROM hubungan_keluarga h
          WHERE h.nik_ortu=j.nik_ortu AND h.nik_anak=?
        ) AND r.tgl_log>=? AND r.tgl_log<?
        GROUP BY r.tgl_log
        """, nik(session), monthStart, monthEnd);
      scheduledMedicineCount = db.queryForObject("""
        SELECT COUNT(*) FROM jadwal_obat j
        WHERE EXISTS (
          SELECT 1 FROM hubungan_keluarga h
          WHERE h.nik_ortu=j.nik_ortu AND h.nik_anak=?
        )
        """, Integer.class, nik(session));
      dueMedicineCount = db.queryForObject("""
        SELECT COUNT(*) FROM jadwal_obat j
        WHERE j.jam_jadwal<=CURRENT_TIME AND EXISTS (
          SELECT 1 FROM hubungan_keluarga h
          WHERE h.nik_ortu=j.nik_ortu AND h.nik_anak=?
        )
        """, Integer.class, nik(session));
    }

    Map<LocalDate, Integer> dailyCompletions = new HashMap<>();
    for (Map<String, Object> row : calendarRows) {
      LocalDate date = ((java.sql.Date) row.get("tanggal")).toLocalDate();
      dailyCompletions.put(date, ((Number) row.get("selesai")).intValue());
    }

    LocalDate today = db.queryForObject("SELECT CURRENT_DATE", java.sql.Date.class).toLocalDate();
    LocalDate firstCalendarDay = monthStart.with(
      java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    List<Map<String, Object>> calendarDays = new ArrayList<>();
    for (int offset = 0; offset < 42; offset++) {
      LocalDate date = firstCalendarDay.plusDays(offset);
      int total = date.isAfter(today) ? 0 : scheduledMedicineCount;
      int selesai = dailyCompletions.getOrDefault(date, 0);
      int due = date.isBefore(today) ? total : date.equals(today) ? dueMedicineCount : 0;
      String status = "empty";
      if (total > 0) {
        if (selesai >= total) {
          status = "complete";
        } else if (date.isBefore(today)) {
          status = selesai == 0 ? "missed" : "partial";
        } else if (selesai > 0) {
          status = "partial";
        } else if (due >= total) {
          status = "missed";
        }
      }
      Map<String, Object> day = new HashMap<>();
      day.put("number", date.getDayOfMonth());
      day.put("accessibleDate", date.format(
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("id"))));
      day.put("currentMonth", YearMonth.from(date).equals(selectedMonth));
      day.put("today", date.equals(today));
      day.put("total", total);
      day.put("selesai", selesai);
      day.put("status", status);
      calendarDays.add(day);
    }

    model.addAttribute("calendarDays", calendarDays);
    model.addAttribute("calendarMonth", selectedMonth.format(
      DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("id"))));
    model.addAttribute("previousMonth", selectedMonth.minusMonths(1));
    model.addAttribute("nextMonth", selectedMonth.plusMonths(1));
    model.addAttribute("monthConfirmationCount", calendarRows.stream()
      .mapToInt(row -> ((Number) row.get("selesai")).intValue()).sum());
    model.addAttribute("role", role(session));
    return "history";
  }
}
