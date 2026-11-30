package id.ac.omibat.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.Map;

import static id.ac.omibat.web.SessionSupport.*;

@Controller
public class DashboardController {
  private final JdbcTemplate db;

  public DashboardController(JdbcTemplate db) { this.db = db; }

  @GetMapping("/dashboard")
  public String dashboard(HttpSession session, Model model) {
    if (!logged(session)) return "redirect:/login";
    String userNik = nik(session);
    String userRole = role(session);
    model.addAttribute("role", userRole);
    model.addAttribute("nik", userNik);
    if ("CAREGIVER".equals(userRole)) {
      List<Map<String,Object>> parents = db.queryForList("""
        SELECT o.nik_ortu,o.nama_ortu,h.hubungan
        FROM hubungan_keluarga h JOIN orang_tua o ON o.nik_ortu=h.nik_ortu
        WHERE h.nik_anak=? ORDER BY o.nama_ortu
        """, userNik);
      model.addAttribute("parents", parents);
      model.addAttribute("scheduleCount", db.queryForObject("""
        SELECT count(*) FROM jadwal_obat j JOIN hubungan_keluarga h ON h.nik_ortu=j.nik_ortu
        WHERE h.nik_anak=?
        """, Integer.class, userNik));
      model.addAttribute("controlCount", db.queryForObject("""
        SELECT count(*) FROM jadwal_kontrol k JOIN hubungan_keluarga h ON h.nik_ortu=k.nik_ortu
        WHERE h.nik_anak=? AND k.tgl_kontrol >= CURRENT_DATE
        """, Integer.class, userNik));
      model.addAttribute("today", db.queryForList("""
        SELECT o.nama_ortu, ob.nama_obat, j.dosis, j.jam_jadwal
        FROM jadwal_obat j JOIN orang_tua o ON o.nik_ortu=j.nik_ortu
        JOIN master_obat ob ON ob.id_obat=j.id_obat
        JOIN hubungan_keluarga h ON h.nik_ortu=j.nik_ortu
        WHERE h.nik_anak=? ORDER BY j.jam_jadwal
        """, userNik));
      return "caregiver-dashboard";
    }

    Map<String,Object> parent = db.queryForMap("SELECT nama_ortu FROM orang_tua WHERE nik_ortu=?", userNik);
    model.addAttribute("nama", parent.get("nama_ortu"));
    model.addAttribute("today", db.queryForList("""
      SELECT j.id_jadwal, ob.nama_obat, ob.satuan, j.dosis, j.frekuensi,
             j.aturan_minum, j.jam_jadwal,
             (SELECT r.status_kepatuhan FROM riwayat_kepatuhan r
              WHERE r.id_jadwal=j.id_jadwal AND r.tgl_log=CURRENT_DATE
              ORDER BY r.id_riwayat DESC LIMIT 1) AS status_hari_ini
      FROM jadwal_obat j JOIN master_obat ob ON ob.id_obat=j.id_obat
      WHERE j.nik_ortu=? ORDER BY j.jam_jadwal
      """, userNik));
    model.addAttribute("controls", db.queryForList("""
      SELECT k.tgl_kontrol,k.dokter_poli,f.nama_faskes,f.tipe_faskes
      FROM jadwal_kontrol k JOIN master_faskes f ON f.id_faskes=k.id_faskes
      WHERE k.nik_ortu=? AND k.tgl_kontrol >= CURRENT_DATE
      ORDER BY k.tgl_kontrol LIMIT 5
      """, userNik));
    return "parent-dashboard";
  }
}
