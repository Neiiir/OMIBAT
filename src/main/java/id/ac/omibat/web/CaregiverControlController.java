package id.ac.omibat.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

import static id.ac.omibat.web.SessionSupport.deny;
import static id.ac.omibat.web.SessionSupport.nik;

@Controller
public class CaregiverControlController {
  private final JdbcTemplate db;
  private final CaregiverQueries caregiverQueries;

  public CaregiverControlController(JdbcTemplate db, CaregiverQueries caregiverQueries) {
    this.db = db;
    this.caregiverQueries = caregiverQueries;
  }

  @GetMapping("/caregiver/kontrol")
  public String controls(HttpSession session, Model model) {
    String redirect = deny(session, "CAREGIVER");
    if (redirect != null) return redirect;
    model.addAttribute("parents", caregiverQueries.connectedParents(nik(session)));
    model.addAttribute("facilities", db.queryForList(
      "SELECT id_faskes,nama_faskes,tipe_faskes FROM master_faskes ORDER BY nama_faskes"));
    model.addAttribute("rows", db.queryForList("""
      SELECT k.id_kontrol,k.nik_ortu,o.nama_ortu,k.dokter_poli,k.tgl_kontrol,f.nama_faskes
      FROM jadwal_kontrol k JOIN orang_tua o ON o.nik_ortu=k.nik_ortu
      JOIN master_faskes f ON f.id_faskes=k.id_faskes
      JOIN hubungan_keluarga h ON h.nik_ortu=k.nik_ortu
      WHERE h.nik_anak=? ORDER BY k.tgl_kontrol
      """, nik(session)));
    return "caregiver-controls";
  }

  @PostMapping("/caregiver/kontrol/simpan")
  public String saveControl(HttpSession session, @RequestParam String nikOrtu,
      @RequestParam int idFaskes, @RequestParam String dokterPoli, @RequestParam String tglKontrol,
      RedirectAttributes redirectAttributes) {
    String redirect = deny(session, "CAREGIVER");
    if (redirect != null) return redirect;
    Integer allowed = db.queryForObject(
      "SELECT count(*) FROM hubungan_keluarga WHERE nik_anak=? AND nik_ortu=?",
      Integer.class, nik(session), nikOrtu);
    if (allowed == null || allowed == 0) {
      redirectAttributes.addFlashAttribute("error", "Orang tua tidak terhubung.");
      return "redirect:/caregiver/kontrol";
    }
    db.update("INSERT INTO jadwal_kontrol(nik_ortu,id_faskes,dokter_poli,tgl_kontrol) VALUES (?,?,?,?)",
      nikOrtu, idFaskes, dokterPoli, LocalDate.parse(tglKontrol));
    redirectAttributes.addFlashAttribute("success", "Jadwal kontrol berhasil disimpan.");
    return "redirect:/caregiver/kontrol";
  }
}
