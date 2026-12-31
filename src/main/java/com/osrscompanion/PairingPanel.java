package com.osrscompanion;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.Arrays;
import java.util.function.Consumer;
import javax.swing.*;
import net.runelite.client.ui.PluginPanel;

final class PairingPanel extends PluginPanel {
 private static final long serialVersionUID=1L;
 private final JLabel status=new JLabel("Loading local pairing…");
 PairingPanel(Consumer<String> pair,Runnable disconnect) {
  super();
  setLayout(new BorderLayout(0,8));
  JPanel form=new JPanel(new GridLayout(0,1,0,8));
  form.add(new JLabel("RuneLedger Sync"));
  form.add(new JLabel("Enable sync in plugin settings."));
  form.add(new JLabel("One-time pairing code (not your password):"));
  JPasswordField code=new JPasswordField();
  form.add(code);
  JButton connect=new JButton("Pair RuneLedger");
  connect.addActionListener(e->{char[] value=code.getPassword();code.setText("");try{pair.accept(new String(value).trim());}finally{Arrays.fill(value,'\0');}});
  form.add(connect);
  JButton stop=new JButton("Disconnect locally");
  stop.addActionListener(e->disconnect.run());
  form.add(stop);
  form.add(status);
  add(form,BorderLayout.NORTH);
 }
 void setStatus(String value){status.setText("<html>"+value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")+"</html>");}
}
