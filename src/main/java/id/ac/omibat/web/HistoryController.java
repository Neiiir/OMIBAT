package id.ac.omibat.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import static id.ac.omibat.web.SessionSupport.*;

@Controller
public class HistoryController {
  private final JdbcTemplate db;

  public HistoryController(JdbcTemplate db) { this.db = db; }

  @GetMapping("/riwayat")
  public String history(HttpSession session, Model model) {
    if (!logged(session)) return "redirect:/login";
    if ("ORANG_TUA".equals(role(session))) {
      model.addAttribute("rows", db.queryForList("""
        SELECT r.tgl_log,r.jam_konfirmasi,r.status_kepatuhan,ob.nama_obat,j.dosis
        FROM riwayat_kepatuhan r JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        JOIN master_obat ob ON ob.id_obat=j.id_obat
        WHERE j.nik_ortu=? ORDER BY r.tgl_log DESC,r.jam_konfirmasi DESC
        """, nik(session)));
    } else {
      model.addAttribute("rows", db.queryForList("""
        SELECT r.tgl_log,r.jam_konfirmasi,r.status_kepatuhan,ob.nama_obat,j.dosis,o.nama_ortu
        FROM riwayat_kepatuhan r JOIN jadwal_obat j ON j.id_jadwal=r.id_jadwal
        JOIN master_obat ob ON ob.id_obat=j.id_obat JOIN orang_tua o ON o.nik_ortu=j.nik_ortu
        JOIN hubungan_keluarga h ON h.nik_ortu=j.nik_ortu
        WHERE h.nik_anak=? ORDER BY r.tgl_log DESC,r.jam_konfirmasi DESC
        """, nik(session)));
    }
    model.addAttribute("role", role(session));
    return "history";
  }
}
