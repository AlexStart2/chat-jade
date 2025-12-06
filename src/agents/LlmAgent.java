package agents;

import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class LlmAgent extends Agent {

    /**
	 * 
	 */
	private static final long serialVersionUID = 1L;

	@Override
    protected void setup() {
        System.out.println("LLM Agent " + getLocalName() + " started.");

        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        ServiceDescription sd = new ServiceDescription();
        sd.setType("llm-service");
        sd.setName("Ollama-Bridge");
        dfd.addServices(sd);
        try {
            DFService.register(this, dfd);
        } catch (FIPAException e) {
            e.printStackTrace();
        }

        addBehaviour(new LlmRequestServer());
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
        } catch (FIPAException e) {
            e.printStackTrace();
        }
        System.out.println("LLM Agent " + getLocalName() + " has shut down.");
    }

    private class LlmRequestServer extends CyclicBehaviour {
        /**
		 * 
		 */
		private static final long serialVersionUID = 1L;

		public void action() {
            ACLMessage msg = myAgent.receive();
            
            if (msg != null) {

                if (msg.getPerformative() == ACLMessage.PROPAGATE && "SHUTDOWN".equals(msg.getContent())) {
                    System.out.println("LLM Bridge received SHUTDOWN signal. Stopping...");
                    myAgent.doDelete();
                    return;
                }

                if (msg.getPerformative() == ACLMessage.REQUEST) {
                    String content = msg.getContent();
                    ACLMessage reply = msg.createReply();

                    try {
                        JSONObject jsonRequest = new JSONObject(content);
                        String task = jsonRequest.getString("task");
                        String textToProcess = jsonRequest.getString("content");
                        String extraParam = jsonRequest.optString("extra_param", "");

                        System.out.println("Agent " + myAgent.getLocalName() + " forwarding: " + task);
                        String pythonResponse = callPythonService(task, textToProcess, extraParam);

                        reply.setPerformative(ACLMessage.INFORM);
                        reply.setContent(pythonResponse);

                    } catch (Exception e) {
                        e.printStackTrace();
                        reply.setPerformative(ACLMessage.FAILURE);
                        reply.setContent("Error processing LLM request");
                    }
                    myAgent.send(reply);
                }
            } else {
                block();
            }
        }
    }


    private String callPythonService(String task, String content, String extraParam) {
        try {
            URL url = URI.create("http://localhost:8000/process").toURL();
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json; utf-8");
            conn.setDoOutput(true);

            JSONObject jsonParam = new JSONObject();
            jsonParam.put("task", task);
            jsonParam.put("content", content);
            jsonParam.put("extra_param", extraParam);

            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = jsonParam.toString().getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder response = new StringBuilder();
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine.trim());
                }
                JSONObject jsonResponse = new JSONObject(response.toString());
                return jsonResponse.getString("result");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return "Error connecting to Python Service";
        }
    }
}