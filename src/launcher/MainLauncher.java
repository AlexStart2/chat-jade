package launcher;

import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;
import jade.wrapper.StaleProxyException;

import java.io.File;
import java.io.IOException;

public class MainLauncher {

    private static Process pythonProcess;

    public static void main(String[] args) {
        System.out.println("🚀 Starting Chat System Ecosystem...");

        // 1. Pornim automat scriptul Python (Brain)
        startPythonBackend();

        // 2. Pornim JADE Platform
        startJadePlatform();
    }

    private static void startPythonBackend() {
        System.out.println("🐍 Launching Python AI Service...");
        try {
            String pythonCmd = "python"; // Fallback la global

            // 1. Verificăm dacă există un Virtual Environment (venv sau .venv)
            // Pe Windows calea este: python_brain/venv/Scripts/python.exe
            File venvPython = new File("python_microservice/venv/Scripts/python.exe");
            File dotVenvPython = new File("python_microservice/.venv/Scripts/python.exe");

            if (venvPython.exists()) {
                pythonCmd = venvPython.getAbsolutePath();
                System.out.println("   -> Using Virtual Environment: " + pythonCmd);
            } else if (dotVenvPython.exists()) {
                pythonCmd = dotVenvPython.getAbsolutePath();
                System.out.println("   -> Using Virtual Environment (.venv): " + pythonCmd);
            } else {
                System.out.println("   -> Warning: VENV not found, trying global python...");
            }

            // 2. Construim comanda
            ProcessBuilder pb = new ProcessBuilder(pythonCmd, "-m", "uvicorn", "llm_service:app", "--reload");
            
            // Setăm folderul de lucru
            pb.directory(new File("python_microservice"));
            
            // Redirecționăm erorile
            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);

            pythonProcess = pb.start();

            // Shutdown Hook
            java.lang.Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n🛑 Stopping Python Service...");
                if (pythonProcess != null) pythonProcess.destroy();
            }));

            Thread.sleep(3000);

        } catch (IOException | InterruptedException e) {
            System.err.println("❌ Failed to start Python! " + e.getMessage());
        }
    }

    private static void startJadePlatform() {
        System.out.println("☕ Launching JADE Platform...");

        // A. Obținem instanța JADE Runtime
        Runtime rt = Runtime.instance();

        // B. Configurăm Profilul (Main Container + GUI)
        Profile p = new ProfileImpl();
        p.setParameter(Profile.GUI, "true"); // Pornește RMA (fereastra mică JADE)
        // p.setParameter(Profile.MAIN_HOST, "localhost");
        // p.setParameter(Profile.MAIN_PORT, "1099");

        // C. Creăm Containerul Principal
        AgentContainer mainContainer = rt.createMainContainer(p);

        try {
            // D. Lansăm Agenții

            // 1. Audit Agent (Adminul)
            AgentController audit = mainContainer.createNewAgent("Audit", "agents.AuditAgent", null);
            audit.start();

            // 2. LLM Bridge Agent
            AgentController llm = mainContainer.createNewAgent("llm", "agents.LlmAgent", null);
            llm.start();

            // 3. User: Alice
            AgentController alice = mainContainer.createNewAgent("Alice", "agents.ChatUserAgent", null);
            alice.start();

            // 4. User: Bob
            AgentController bob = mainContainer.createNewAgent("Bob", "agents.ChatUserAgent", null);
            bob.start();

            System.out.println("✅ System Fully Operational!");

        } catch (StaleProxyException e) {
            e.printStackTrace();
        }
    }
}