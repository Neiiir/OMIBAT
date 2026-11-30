package id.ac.omibat.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalTime;

import static id.ac.omibat.web.SessionSupport.deny;
import static id.ac.omibat.web.SessionSupport.nik;

@Controller
public class CaregiverScheduleController {
  private final JdbcTemplate db;
  private final CaregiverQueries caregiverQueries;

  public CaregiverScheduleController(JdbcTemplate db, CaregiverQueries caregiverQueries) {
    this.db = db;
    this.caregiverQueries = caregiverQueries;
  }

  @GetMapping("/caregiver/jadwal")
  public String caregiverSchedule(HttpSession session, Model model) {
    String redirect = deny(session, "CAREGIVER");
    if (redirect != null) return redirect;
    model.addAttribute("rows", db.queryForList("""
      SELECT j.id_jadwal,o.nama_ortu,j.nik_ortu,ob.nama_obat,ob.satuan,j.dosis,j.frekuensi,j.aturan_minum,j.jam_jadwal
      FROM jadwal_obat j JOIN orang_tua o ON o.nik_ortu=j.nik_ortu
      JOIN master_obat ob ON ob.id_obat=j.id_obat
      JOIN hubungan_keluarga h ON h.nik_ortu=j.nik_ortu
      WHERE h.nik_anak=? ORDER BY o.nama_ortu,j.jam_jadwal
      """, nik(session)));
    model.addAttribute("parents", caregiverQueries.connectedParents(nik(session)));
    model.addAttribute("medicines", db.queryForList("SELECT id_obat,nama_obat,satuan FROM master_obat ORDER BY nama_obat"));
    return "caregiver-schedule";
  }

  @PostMapping("/caregiver/jadwal/simpan")
  public String saveSchedule(HttpSession session, @RequestParam String nikOrtu,
      @RequestParam Integer idObat, @RequestParam String dosis, @RequestParam String frekuensi,
      @RequestParam String aturanMinum, @RequestParam String jamJadwal, RedirectAttributes redirectAttributes) {
    String redirect = deny(session, "CAREGIVER");
    if (redirect != null) return redirect;
    Integer allowed = db.queryForObject(
      "SELECT count(*) FROM hubungan_keluarga WHERE nik_anak=? AND nik_ortu=?",
      Integer.class, nik(session), nikOrtu);
    if (allowed == null || allowed == 0) {
      redirectAttributes.addFlashAttribute("error", "Orang tua tersebut bukan anggota keluarga yang terhubung.");
      return "redirect:/caregiver/jadwal";
    }
    db.update("INSERT INTO jadwal_obat(nik_ortu,id_obat,dosis,frekuensi,aturan_minum,jam_jadwal) VALUES (?,?,?,?,?,?)",
      nikOrtu, idObat, dosis, frekuensi, aturanMinum, LocalTime.parse(jamJadwal));
    redirectAttributes.addFlashAttribute("success", "Jadwal obat berhasil ditambahkan.");
    return "redirect:/caregiver/jadwal";
  }

  @PostMapping("/caregiver/jadwal/{id}/hapus")
  public String deleteSchedule(HttpSession session, @PathVariable int id, RedirectAttributes redirectAttributes) {
    String redirect = deny(session, "CAREGIVER");
    if (redirect != null) return redirect;
    db.update("""
      DELETE FROM jadwal_obat j USING hubungan_keluarga h
      WHERE j.id_jadwal=? AND h.nik_ortu=j.nik_ortu AND h.nik_anak=?
      """, id, nik(session));
    redirectAttributes.addFlashAttribute("success", "Jadwal dihapus jika termasuk keluarga yang terhubung.");
    return "redirect:/caregiver/jadwal";
  }
}
