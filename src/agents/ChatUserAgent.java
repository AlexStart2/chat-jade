package agents;

import gui.ChatGui;
import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import org.json.JSONObject;

import javax.swing.*;
import java.util.HashMap;
import java.util.Map;

public class ChatUserAgent extends Agent {
    /**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	private ChatGui gui;
    private AID llmServiceAgent;
    private AID auditAgent;

    @Override
    protected void setup() {
        System.out.println("User Agent " + getLocalName() + " starting...");


        SwingUtilities.invokeLater(() -> {
            gui = new ChatGui(ChatUserAgent.this);
            gui.setVisible(true);
        });


        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("chat-peer");
        sd.setName(getLocalName());
        dfd.addServices(sd);
        try {
            DFService.register(this, dfd);
        } catch (FIPAException e) {
            e.printStackTrace();
        }


        addBehaviour(new TickerBehaviour(this, 20000) {
            @Override
            protected void onTick() {
                searchForAgents();
            }
        });

        addBehaviour(new ChatListener());
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException e) {
            // Ignore error if it wasn't register
        }
        
        if (gui != null) {
            SwingUtilities.invokeLater(() -> gui.dispose());
        }
        
        System.out.println("Chat Agent " + getLocalName() + " terminated.");
    }

    public void sendMessage(AID receiver, String content) {
        ACLMessage msg = new ACLMessage(ACLMessage.INFORM);
        msg.addReceiver(receiver);
        msg.setContent(content);
        send(msg);

        utils.HistoryManager.writeLog(getLocalName(), receiver.getLocalName(), content, "OUT");
        sendAuditLog("Sent message to " + receiver.getLocalName());
    }

    public void callLlmService(String task, String content, String extraParam) {
        if (llmServiceAgent == null) {
            if (gui != null) gui.logSystemMessage("LLM Agent not found...");
            searchForAgents();
            return;
        }

        ACLMessage msg = new ACLMessage(ACLMessage.REQUEST);
        msg.addReceiver(llmServiceAgent);
        
        JSONObject json = new JSONObject();
        json.put("task", task);
        json.put("content", content);

        json.put("extra_param", extraParam != null ? extraParam : "");
        
        msg.setContent(json.toString());
        
        String logNote = "(" + task + (extraParam != null ? " -> " + extraParam : "") + ") " + content;
        utils.HistoryManager.writeLog(getLocalName(), "AI-Assistant", logNote, "OUT");
        
        send(msg);
        sendAuditLog("Used AI Service for task: " + task);
    }

    private void searchForAgents() {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("chat-peer");
        template.addServices(sd);

        try {
            DFAgentDescription[] result = DFService.search(this, template);
            Map<String, AID> foundAgents = new HashMap<>();
            
            for (DFAgentDescription dfd : result) {
                AID aid = dfd.getName();
                if (!aid.equals(getAID())) {
                    foundAgents.put(aid.getLocalName(), aid);
                }
            }
            if (gui != null) {
                gui.updateUserList(foundAgents);
            }
            

            ServiceDescription sdLlm = new ServiceDescription();
            sdLlm.setType("llm-service");
            DFAgentDescription templateLlm = new DFAgentDescription();
            templateLlm.addServices(sdLlm);
            
            DFAgentDescription[] resultLlm = DFService.search(this, templateLlm);
            if (resultLlm.length > 0) {
                llmServiceAgent = resultLlm[0].getName();
            }

        } catch (FIPAException e) {
            e.printStackTrace();
        }
        
        ServiceDescription sdAudit = new ServiceDescription();
        sdAudit.setType("audit-service");
        DFAgentDescription templateAudit = new DFAgentDescription();
        templateAudit.addServices(sdAudit);

        try {
            DFAgentDescription[] resultAudit = DFService.search(this, templateAudit);
            if (resultAudit.length > 0) {
                auditAgent = resultAudit[0].getName();
            }
        } catch (FIPAException e) { e.printStackTrace(); }
    }
    
    private void sendAuditLog(String action) {
        if (auditAgent == null) return;

        ACLMessage msg = new ACLMessage(ACLMessage.INFORM);
        msg.addReceiver(auditAgent);
        msg.setContent(action);
        send(msg);
    }

    private class ChatListener extends CyclicBehaviour {
        /**
		 * 
		 */
		private static final long serialVersionUID = 1L;

		public void action() {
            ACLMessage msg = myAgent.receive();
            if (msg != null) {
            	if (msg.getPerformative() == ACLMessage.PROPAGATE && "SHUTDOWN".equals(msg.getContent())) {
                    System.out.println(getLocalName() + " received SHUTDOWN signal.");
                    if (gui != null) gui.dispose();
                    myAgent.doDelete();
                    return;
                }
	            if (msg.getPerformative() == ACLMessage.INFORM) {
	                String senderName = msg.getSender().getLocalName();
	                String content = msg.getContent();
	
	                boolean isAI = senderName.contains("llm") || senderName.contains("Bridge");
	                String partnerName = isAI ? "AI-Assistant" : senderName;
	
	                utils.HistoryManager.writeLog(myAgent.getLocalName(), partnerName, content, "IN");
	
	                if (gui != null) {
	                    gui.receiveMessage(senderName, content);
	                }
	            }
            } else {
                block();
            }
        }
    }
}