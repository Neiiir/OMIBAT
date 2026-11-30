package id.ac.omibat.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Map;

import static id.ac.omibat.web.SessionSupport.deny;
import static id.ac.omibat.web.SessionSupport.nik;

@Controller
public class MedicationController {
  private final JdbcTemplate db;

  public MedicationController(JdbcTemplate db) { this.db = db; }

  @PostMapping("/orang-tua/konfirmasi/{id}")
  public String confirm(HttpSession session, @PathVariable int id, RedirectAttributes redirectAttributes) {
    String redirect = deny(session, "ORANG_TUA");
    if (redirect != null) return redirect;
    List<Map<String,Object>> rows = db.queryForList(
      "SELECT id_jadwal FROM jadwal_obat WHERE id_jadwal=? AND nik_ortu=?", id, nik(session));
    if (rows.isEmpty()) {
      redirectAttributes.addFlashAttribute("error", "Jadwal tidak ditemukan.");
      return "redirect:/dashboard";
    }
    Integer exists = db.queryForObject(
      "SELECT count(*) FROM riwayat_kepatuhan WHERE id_jadwal=? AND tgl_log=CURRENT_DATE AND status_kepatuhan='SELESAI'",
      Integer.class, id);
    if (exists == null || exists == 0) {
      db.update("INSERT INTO riwayat_kepatuhan(id_jadwal,tgl_log,jam_konfirmasi,status_kepatuhan) VALUES (?,CURRENT_DATE,CURRENT_TIME,'SELESAI')", id);
    }
    redirectAttributes.addFlashAttribute("success", "Konfirmasi minum obat berhasil dicatat.");
    return "redirect:/dashboard";
  }
}
