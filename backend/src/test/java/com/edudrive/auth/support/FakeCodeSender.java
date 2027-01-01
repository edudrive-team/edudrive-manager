package com.edudrive.auth.support;

import com.edudrive.auth.domain.port.CodeSender;
import com.edudrive.auth.domain.port.EmailChangeNotice;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Remplace l'envoi de M4 : garde les messages en mémoire et peut simuler une panne. */
public class FakeCodeSender implements CodeSender, EmailChangeNotice {
  public final List<Change> emailChanges = new CopyOnWriteArrayList<>();
  public final List<CodeMessage> sent = new CopyOnWriteArrayList<>();
  public volatile boolean broken;

  @Override
  public void send(CodeMessage message) {
    if (broken) throw new IllegalStateException("panne simulée");
    sent.add(message);
  }

  @Override
  public void emailChanged(Change change) {
    emailChanges.add(change);
  }

  public CodeMessage last() {
    return sent.get(sent.size() - 1);
  }

  public String lastCode() {
    return sent.get(sent.size() - 1).code();
  }

  public void reset() {
    sent.clear();
    emailChanges.clear();
    broken = false;
  }

  @TestConfiguration(proxyBeanMethods = false)
  public static class Config {
    @Bean
    @Primary
    FakeCodeSender fakeCodeSender() {
      return new FakeCodeSender();
    }
  }
}
