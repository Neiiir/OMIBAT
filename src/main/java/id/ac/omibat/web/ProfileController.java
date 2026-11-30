package id.ac.omibat.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import static id.ac.omibat.web.SessionSupport.*;

@Controller
public class ProfileController {
  private final JdbcTemplate db;

  public ProfileController(JdbcTemplate db) { this.db = db; }

  @GetMapping("/profil")
  public String profile(HttpSession session, Model model) {
    if (!logged(session)) return "redirect:/login";
    if ("CAREGIVER".equals(role(session))) {
      model.addAttribute("profile", db.queryForMap(
        "SELECT nama_anak AS nama,no_telp_anak AS telepon,nik_anak AS nik FROM anak_caregiver WHERE nik_anak=?",
        nik(session)));
    } else {
      model.addAttribute("profile", db.queryForMap(
        "SELECT nama_ortu AS nama,no_telp_ortu AS telepon,nik_ortu AS nik FROM orang_tua WHERE nik_ortu=?",
        nik(session)));
    }
    model.addAttribute("role", role(session));
    return "profile";
  }
}
