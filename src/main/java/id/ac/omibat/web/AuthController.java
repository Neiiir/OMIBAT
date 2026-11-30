package id.ac.omibat.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

import static id.ac.omibat.web.SessionSupport.logged;

@Controller
public class AuthController {
  private final JdbcTemplate db;
  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

  public AuthController(JdbcTemplate db) { this.db = db; }

  @GetMapping("/")
  public String root(HttpSession session) {
    return logged(session) ? "redirect:/dashboard" : "redirect:/login";
  }

  @GetMapping("/login")
  public String login(HttpSession session) {
    return logged(session) ? "redirect:/dashboard" : "login";
  }

  @PostMapping("/login")
  public String doLogin(@RequestParam String nik, @RequestParam String password,
      HttpSession session, Model model) {
    List<Map<String,Object>> rows = db.queryForList(
      "SELECT nik, peran, password_hash FROM akun_pengguna WHERE nik = ?", nik.trim());
    if (rows.isEmpty() || !encoder.matches(password, (String)rows.get(0).get("password_hash"))) {
      model.addAttribute("error", "NIK atau password tidak sesuai.");
      return "login";
    }
    session.setAttribute("nik", rows.get(0).get("nik").toString());
    session.setAttribute("role", rows.get(0).get("peran").toString());
    return "redirect:/dashboard";
  }

  @GetMapping("/daftar-akun")
  public String register() { return "register"; }

  @PostMapping("/daftar-akun")
  public String doRegister(@RequestParam String nik, @RequestParam String password,
      @RequestParam String confirmPassword, Model model) {
    nik = nik.trim();
    if (!nik.matches("\\d{16}") || password.length() < 8 || !password.equals(confirmPassword)) {
      model.addAttribute("error", "Pastikan NIK terdiri dari 16 digit, password minimal 8 karakter, dan konfirmasi sama.");
      return "register";
    }
    boolean caregiver = !db.queryForList("SELECT nik_anak FROM anak_caregiver WHERE nik_anak=?", nik).isEmpty();
    boolean parent = !db.queryForList("SELECT nik_ortu FROM orang_tua WHERE nik_ortu=?", nik).isEmpty();
    if (caregiver == parent) {
      model.addAttribute("error", "NIK tidak ditemukan atau terdaftar ganda. Pastikan data caregiver/orang tua sudah dimasukkan ke database.");
      return "register";
    }
    if (!db.queryForList("SELECT nik FROM akun_pengguna WHERE nik=?", nik).isEmpty()) {
      model.addAttribute("error", "Akun untuk NIK ini sudah terdaftar. Silakan login.");
      return "register";
    }
    db.update("INSERT INTO akun_pengguna(nik,peran,password_hash) VALUES (?,?,?)",
      nik, caregiver ? "CAREGIVER" : "ORANG_TUA", encoder.encode(password));
    return "redirect:/login?registered";
  }

  @GetMapping("/logout")
  public String logout(HttpSession session) {
    session.invalidate();
    return "redirect:/login";
  }
}
