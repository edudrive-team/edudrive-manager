package com.edudrive.auth.domain.port;

/** Prévenir l'ancien email qu'il n'est plus celui du compte. Appelé après le commit. */
public interface EmailChangeNotice {
  record Change(String oldEmail, String firstName) {
    @Override
    public String toString() {
      return "EmailChange";
    }
  }

  void emailChanged(Change change);
}
