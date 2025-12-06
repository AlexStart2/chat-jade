package agents;

import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.AMSService;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.AMSAgentDescription;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.SearchConstraints;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate; // <--- IMPORT IMPORTANT

import javax.swing.*;
import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class AuditAgent extends Agent {
    /**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	private JFrame frame;
    private JTextArea logArea;

    @Override
    protected void setup() {
        setupGui();

        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("audit-service");
        sd.setName("Central-Logger");
        dfd.addServices(sd);
        try {
            DFService.register(this, dfd);
        } catch (FIPAException e) {
            e.printStackTrace();
        }

        MessageTemplate excludeAMS = MessageTemplate.not(MessageTemplate.MatchSender(getAMS()));
        MessageTemplate excludeDF = MessageTemplate.not(MessageTemplate.MatchSender(getDefaultDF()));
        MessageTemplate loggerTemplate = MessageTemplate.and(excludeAMS, excludeDF);

        addBehaviour(new CyclicBehaviour() {
            @Override
            public void action() {
                ACLMessage msg = myAgent.receive(loggerTemplate);
                
                if (msg != null) {
                    String sender = msg.getSender().getLocalName();
                    String content = msg.getContent();
                    
                    String timestamp = new SimpleDateFormat("[HH:mm:ss]").format(new Date());
                    String logEntry = timestamp + " EVENT from " + sender + ": " + content + "\n";
                    
                    if (logArea != null) {
                        SwingUtilities.invokeLater(() -> {
                            logArea.append(logEntry);
                            logArea.setCaretPosition(logArea.getDocument().getLength());
                        });
                    }
                } else {
                    block();
                }
            }
        });
    }

    @Override
    protected void takeDown() {
        try { DFService.deregister(this); } catch (Exception e) {}
        SwingUtilities.invokeLater(() -> {
            if (frame != null) frame.dispose();
        });
    }

    private void setupGui() {
        SwingUtilities.invokeLater(() -> {
            frame = new JFrame("System Audit Monitor (ADMIN)");
            frame.setSize(400, 600);
            frame.setLocation(50, 50);
            frame.setLayout(new BorderLayout());

            logArea = new JTextArea();
            logArea.setEditable(false);
            logArea.setBackground(Color.BLACK);
            logArea.setForeground(Color.GREEN);
            logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
            logArea.append("Audit Agent started. Waiting for logs...\n");

            frame.add(new JScrollPane(logArea), BorderLayout.CENTER);

            JButton killBtn = new JButton("⚠️ SHUTDOWN SYSTEM ⚠️");
            killBtn.setBackground(Color.RED);
            killBtn.setForeground(Color.WHITE);
            killBtn.setFont(new Font("SansSerif", Font.BOLD, 14));
            
            killBtn.addActionListener(e -> new Thread(this::shutdownSystem).start());
            
            frame.add(killBtn, BorderLayout.SOUTH);
            frame.setVisible(true);
        });
    }

    private void shutdownSystem() {
        int confirm = JOptionPane.showConfirmDialog(frame, 
            "Are you sure you want to kill ALL agents and stop the platform?", 
            "Emergency Shutdown", JOptionPane.YES_NO_OPTION);
            
        if (confirm != JOptionPane.YES_OPTION) return;

        SwingUtilities.invokeLater(() -> logArea.append("\n[SYSTEM] INITIATING GLOBAL SHUTDOWN via AMS...\n"));

        AMSAgentDescription [] agents = null;
        try {
            SearchConstraints c = new SearchConstraints();
            c.setMaxResults(-1L);
            agents = AMSService.search(this, new AMSAgentDescription(), c);
        } catch (FIPAException e) {
            e.printStackTrace();
        }

        if (agents != null) {
            ACLMessage killMsg = new ACLMessage(ACLMessage.PROPAGATE);
            killMsg.setContent("SHUTDOWN");
            int count = 0;

            for (AMSAgentDescription agent : agents) {
                AID aid = agent.getName();
                String localName = aid.getLocalName();

                if (!aid.equals(getAID()) && 
                    !"ams".equalsIgnoreCase(localName) && 
                    !"df".equalsIgnoreCase(localName) && 
                    !"rma".equalsIgnoreCase(localName)) {
                    
                    killMsg.addReceiver(aid);
                    count++;
                }
            }
            
            if (count > 0) {
                send(killMsg);
                String msg = "[SYSTEM] Sent KILL signal to " + count + " agents.\n";
                SwingUtilities.invokeLater(() -> logArea.append(msg));
            } else {
                 SwingUtilities.invokeLater(() -> logArea.append("[SYSTEM] No external agents found to kill.\n"));
            }
        }

        try { Thread.sleep(1000); } catch (InterruptedException e) {}
        
        SwingUtilities.invokeLater(() -> {
            if (frame != null) frame.dispose();
        });
        
        System.exit(0);
    }
}