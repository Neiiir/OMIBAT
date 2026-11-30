package id.ac.omibat.web;

import jakarta.servlet.http.HttpSession;

final class SessionSupport {
  private SessionSupport() {}

  static String role(HttpSession session) { return (String)session.getAttribute("role"); }
  static String nik(HttpSession session) { return (String)session.getAttribute("nik"); }
  static boolean logged(HttpSession session) { return role(session) != null && nik(session) != null; }

  static String deny(HttpSession session, String required) {
    if (!logged(session)) return "redirect:/login";
    if (!required.equals(role(session))) return "redirect:/dashboard";
    return null;
  }
}
