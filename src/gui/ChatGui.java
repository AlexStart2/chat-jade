package gui;

import agents.ChatUserAgent;
import jade.core.AID;
import utils.HistoryManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;

public class ChatGui extends JFrame {
    /**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	private ChatUserAgent myAgent;
    private JTextPane chatPane;
    private StyledDocument doc;
    private JTextField inputField;
    private JList<String> userList;
    private DefaultListModel<String> listModel;
    private Set<String> unreadSenders = new HashSet<>();
    
    private String currentChatPartner = null;
    
    private Map<String, AID> agentMap = new HashMap<>();

    public ChatGui(ChatUserAgent agent) {
        this.myAgent = agent;
        
        setTitle("💬 Chat Agent: " + agent.getLocalName());
        setSize(800, 550);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        //  Header
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(new Color(60, 63, 65));
        headerPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        JLabel titleLabel = new JLabel("Eco-System: " + agent.getLocalName(), SwingConstants.CENTER);
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 16));
        headerPanel.add(titleLabel, BorderLayout.CENTER);
        add(headerPanel, BorderLayout.NORTH);

        
        // User list
        listModel = new DefaultListModel<>();
        userList = new JList<>(listModel);
        userList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userList.setFixedCellHeight(30);

        userList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                Component c = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                
                String userName = (String) value;
                
                if (unreadSenders.contains(userName)) {
                    setFont(getFont().deriveFont(Font.BOLD));
                    setText("🔴 " + userName);
                    setForeground(Color.RED);
                } else {

                    setFont(getFont().deriveFont(Font.PLAIN));

                    setForeground(isSelected ? list.getSelectionForeground() : list.getForeground());
                }
                return c;
            }
        });

        userList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                String selected = userList.getSelectedValue();
                if (selected != null) {
                    if (unreadSenders.contains(selected)) {
                        unreadSenders.remove(selected);
                        userList.repaint();
                    }

                    if (!selected.equals(currentChatPartner)) {
                        currentChatPartner = selected;
                        loadChatHistory(currentChatPartner);
                    }
                }
            }
        });
        
        JPanel listPanel = new JPanel(new BorderLayout());
        listPanel.setBorder(BorderFactory.createTitledBorder("👥 Online Users"));
        listPanel.add(new JScrollPane(userList), BorderLayout.CENTER);
        listPanel.setPreferredSize(new Dimension(200, 0));


        chatPane = new JTextPane();
        chatPane.setEditable(false);
        chatPane.setFont(new Font("Monospaced", Font.PLAIN, 14));
        chatPane.setMargin(new Insets(10, 10, 10, 10));
        doc = chatPane.getStyledDocument();
        
        JScrollPane scrollPane = new JScrollPane(chatPane);
        
        // Split Pane
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, listPanel, scrollPane);
        splitPane.setDividerLocation(200);
        add(splitPane, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout(5, 5));
        bottomPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        
        inputField = new JTextField();
        inputField.setFont(new Font("SansSerif", Font.PLAIN, 14));
        

        JPanel buttonPanel = new JPanel(new GridLayout(1, 4, 5, 0));
        
        String[] languages = {"French", "German", "Spanish", "Italian", "Romanian", "English"};
        JComboBox<String> langBox = new JComboBox<>(languages);
        langBox.setPreferredSize(new Dimension(80, 25)); // Mai micuț
        
        JButton sendBtn = createButton("Send ➤", new Color(0, 102, 204));
        JButton botBtn = createButton("Ask AI 🤖", new Color(102, 0, 153));
        JButton transBtn = createButton("Translate", new Color(0, 153, 51));
        JButton modBtn = createButton("Moderator 🛡️", new Color(204, 102, 0));
        
        
        
        // Actions
        sendBtn.addActionListener(e -> sendMessage());
        botBtn.addActionListener(e -> sendToAI("chat", ""));
        transBtn.addActionListener(e -> {
            String selectedLang = (String) langBox.getSelectedItem();
            sendToAI("translate", selectedLang);
        });
        
        modBtn.addActionListener(e -> sendToAI("moderate", ""));

        // Send on Enter
        inputField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    sendMessage();
                }
            }
        });

        buttonPanel.add(sendBtn);
        buttonPanel.add(botBtn);
        buttonPanel.add(langBox);
        buttonPanel.add(transBtn);
        buttonPanel.add(modBtn);
        
        bottomPanel.add(inputField, BorderLayout.CENTER);
        bottomPanel.add(buttonPanel, BorderLayout.SOUTH);
        add(bottomPanel, BorderLayout.SOUTH);

        // Close
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                myAgent.doDelete();
            }
        });
    }


    private JButton createButton(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);

        btn.setOpaque(true);
        btn.setBorderPainted(false); 
        btn.setFont(new Font("SansSerif", Font.BOLD, 12));
        return btn;
    }

    private void sendMessage() {
        String content = inputField.getText().trim();
        if (content.isEmpty()) return;
        

        if (userList.getSelectedValue() != null) {
            String partner = userList.getSelectedValue();
            currentChatPartner = partner;
            
            AID receiver = agentMap.get(partner);
            myAgent.sendMessage(receiver, content);
            
            appendStyledMessage("ME", content, Color.BLUE, null);
            inputField.setText("");
        } 

        else if ("AI-Assistant".equals(currentChatPartner)) {
            JOptionPane.showMessageDialog(this, "Use the 'Ask AI' button for AI chat.");
        }
        else {
             JOptionPane.showMessageDialog(this, "Select a user first!");
        }
    }

    private void sendToAI(String task, String extra) {
        String content = inputField.getText().trim();
        currentChatPartner = "AI-Assistant";
        userList.setSelectedValue(null, false);
        loadChatHistory(currentChatPartner);
        if (content.isEmpty()) return;
        
        myAgent.callLlmService(task, content, extra); 
        
        if (task.equals("chat")) {
             appendStyledMessage("ME", content, new Color(102, 0, 153), null);
        }
        inputField.setText("");
    }


    public void receiveMessage(String sender, String content) {
        SwingUtilities.invokeLater(() -> {
            boolean isAI = sender.toLowerCase().contains("llm") || sender.toLowerCase().contains("bridge");
            String effectiveSender = isAI ? "AI-Assistant" : sender;

            if (effectiveSender.equals(currentChatPartner)) {
                Color c = isAI ? new Color(102, 0, 153) : new Color(0, 102, 51);
                appendStyledMessage(effectiveSender, content, c, null);
            } 
            else {
                if (!unreadSenders.contains(effectiveSender)) {
                    unreadSenders.add(effectiveSender);
                    userList.repaint();
                }
                
                Toolkit.getDefaultToolkit().beep(); 
            }
        });
    }

    private void appendStyledMessage(String sender, String msg, Color color, String specificTime) {
        try {
            SimpleAttributeSet keyWord = new SimpleAttributeSet();
            StyleConstants.setForeground(keyWord, color);
            StyleConstants.setBold(keyWord, true);
            
            SimpleAttributeSet textStyle = new SimpleAttributeSet();
            StyleConstants.setForeground(textStyle, Color.BLACK);
            

            String time = (specificTime != null) ? specificTime : new SimpleDateFormat("[HH:mm:ss]").format(new Date());
            
            doc.insertString(doc.getLength(), time + " ", textStyle);
            doc.insertString(doc.getLength(), sender + ": ", keyWord);
            doc.insertString(doc.getLength(), msg + "\n", textStyle);
            
            chatPane.setCaretPosition(doc.getLength());
        } catch (BadLocationException e) { e.printStackTrace(); }
    }

    public void updateUserList(Map<String, AID> newMap) {
        SwingUtilities.invokeLater(() -> {
            String selected = userList.getSelectedValue();
            
            agentMap = newMap;
            listModel.clear();
            for (String name : agentMap.keySet()) {
                listModel.addElement(name);
            }
            
            if (selected != null && agentMap.containsKey(selected)) {
                userList.setSelectedValue(selected, true);
            }
        });
    }
    
    public void logSystemMessage(String msg) {
        SwingUtilities.invokeLater(() -> {
             try {
                SimpleAttributeSet style = new SimpleAttributeSet();
                StyleConstants.setForeground(style, Color.GRAY);
                StyleConstants.setItalic(style, true);
                doc.insertString(doc.getLength(), "⚠ SYSTEM: " + msg + "\n", style);
            } catch (BadLocationException e) {}
        });
    }
    
    
    private void loadChatHistory(String partnerName) {
        chatPane.setText("");
        doc = chatPane.getStyledDocument();
        
        java.util.List<String> lines = HistoryManager.readHistory(myAgent.getLocalName(), partnerName);
        
        for (String line : lines) {
            String[] parts = line.split(" \\| ", 3);
            if (parts.length == 3) {
                String timestamp = parts[0]; // [HH:mm]
                String dir = parts[1];       // IN or OUT
                String content = parts[2];   // Message
                
                if (dir.equals("OUT")) {
                    appendStyledMessage("ME", content, Color.BLUE, timestamp);
                } else {
                    Color c = partnerName.equals("AI-Assistant") ? new Color(102, 0, 153) : new Color(0, 102, 51);
                    appendStyledMessage(partnerName, content, c, timestamp);
                }
            }
        }
    }
    
    
}