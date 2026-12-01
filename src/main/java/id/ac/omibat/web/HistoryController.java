package id.ac.omibat.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static id.ac.omibat.web.SessionSupport.*;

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
    if ("ORANG_TUA".equals(role(session))) {
      model.addAttribute("rows", db.queryForList("""
        SELECT r.tgl_log,r.jam_konfirmasi,r.status_kepatuhan,ob.nama_obat,j.dosis
        FROM riwayat_kepatuhan r JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        JOIN master_obat ob ON ob.id_obat=j.id_obat
        WHERE j.nik_ortu=? ORDER BY r.tgl_log DESC,r.jam_konfirmasi DESC
        """, nik(session)));
      calendarRows = db.queryForList("""
        SELECT r.tgl_log AS tanggal, COUNT(*) AS total,
               COUNT(*) FILTER (WHERE r.status_kepatuhan='SELESAI') AS selesai
        FROM riwayat_kepatuhan r
        JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        WHERE j.nik_ortu=? AND r.tgl_log>=? AND r.tgl_log<?
        GROUP BY r.tgl_log
        """, nik(session), monthStart, monthEnd);
    } else {
      model.addAttribute("rows", db.queryForList("""
        SELECT r.tgl_log,r.jam_konfirmasi,r.status_kepatuhan,ob.nama_obat,j.dosis,o.nama_ortu
        FROM riwayat_kepatuhan r JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        JOIN master_obat ob ON ob.id_obat=j.id_obat JOIN orang_tua o ON o.nik_ortu=j.nik_ortu
        JOIN hubungan_keluarga h ON h.nik_ortu=j.nik_ortu
        WHERE h.nik_anak=? ORDER BY r.tgl_log DESC,r.jam_konfirmasi DESC
        """, nik(session)));
      calendarRows = db.queryForList("""
        SELECT r.tgl_log AS tanggal, COUNT(*) AS total,
               COUNT(*) FILTER (WHERE r.status_kepatuhan='SELESAI') AS selesai
        FROM riwayat_kepatuhan r
        JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        WHERE EXISTS (
          SELECT 1 FROM hubungan_keluarga h
          WHERE h.nik_ortu=j.nik_ortu AND h.nik_anak=?
        ) AND r.tgl_log>=? AND r.tgl_log<?
        GROUP BY r.tgl_log
        """, nik(session), monthStart, monthEnd);
    }

    Map<LocalDate, Map<String, Integer>> dailyCounts = new HashMap<>();
    for (Map<String, Object> row : calendarRows) {
      LocalDate date = ((java.sql.Date) row.get("tanggal")).toLocalDate();
      dailyCounts.put(date, Map.of(
        "total", ((Number) row.get("total")).intValue(),
        "selesai", ((Number) row.get("selesai")).intValue()
      ));
    }

    LocalDate firstCalendarDay = monthStart.with(
      java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    List<Map<String, Object>> calendarDays = new ArrayList<>();
    for (int offset = 0; offset < 42; offset++) {
      LocalDate date = firstCalendarDay.plusDays(offset);
      Map<String, Integer> counts = dailyCounts.getOrDefault(date, Map.of("total", 0, "selesai", 0));
      Map<String, Object> day = new HashMap<>();
      day.put("number", date.getDayOfMonth());
      day.put("accessibleDate", date.format(
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("id"))));
      day.put("currentMonth", YearMonth.from(date).equals(selectedMonth));
      day.put("today", date.equals(LocalDate.now()));
      day.put("total", counts.get("total"));
      day.put("selesai", counts.get("selesai"));
      day.put("status", counts.get("total") == 0 ? "empty"
        : counts.get("total").equals(counts.get("selesai")) ? "complete" : "partial");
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
