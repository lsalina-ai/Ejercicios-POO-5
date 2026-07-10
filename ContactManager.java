import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.ArrayList;


public class ContactManager {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) { }
            new ContactManagerUI().setVisible(true);
        });
    }
}


class Contact {
    private String name;
    private String phone;

    public Contact(String name, String phone) {
        this.name = name;
        this.phone = phone;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }


    public String toFileLine() {
        return name + "," + phone;
    }


    public static Contact fromFileLine(String line) {
        String[] parts = line.split(",", 2);
        if (parts.length < 2) return null;
        return new Contact(parts[0].trim(), parts[1].trim());
    }
}


class ContactFileDAO {

    private final Path filePath;

    public ContactFileDAO(String fileName) {
        this.filePath = Paths.get(fileName);
        try {
            if (!Files.exists(filePath)) {
                Files.createFile(filePath);
            }
        } catch (IOException e) {
            throw new RuntimeException("No se pudo crear el archivo de datos: " + e.getMessage());
        }
    }


    public synchronized void create(Contact c) throws IOException {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(filePath.toFile(), true))) {
            bw.write(c.toFileLine());
            bw.newLine();
        }
    }


    public synchronized List<Contact> readAll() throws IOException {
        List<Contact> list = new ArrayList<>();
        if (!Files.exists(filePath)) return list;
        try (BufferedReader br = new BufferedReader(new FileReader(filePath.toFile()))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                Contact c = Contact.fromFileLine(line);
                if (c != null) list.add(c);
            }
        }
        return list;
    }


    public synchronized boolean update(String originalName, Contact updated) throws IOException {
        List<Contact> all = readAll();
        boolean found = false;
        for (Contact c : all) {
            if (c.getName().equalsIgnoreCase(originalName)) {
                c.setName(updated.getName());
                c.setPhone(updated.getPhone());
                found = true;
                break;
            }
        }
        if (found) rewriteFile(all);
        return found;
    }


    public synchronized boolean delete(String name) throws IOException {
        List<Contact> all = readAll();
        boolean removed = all.removeIf(c -> c.getName().equalsIgnoreCase(name));
        if (removed) rewriteFile(all);
        return removed;
    }


    private void rewriteFile(List<Contact> contacts) throws IOException {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(filePath.toFile(), false))) {
            for (Contact c : contacts) {
                bw.write(c.toFileLine());
                bw.newLine();
            }
        }
    }
}


class ContactManagerUI extends JFrame {

    private final ContactFileDAO dao = new ContactFileDAO("contacts.txt");

    private JTextField nameField;
    private JTextField phoneField;
    private JTable table;
    private DefaultTableModel tableModel;
    private JLabel statusLabel;

    public ContactManagerUI() {
        setTitle("Gestor de Contactos");
        setSize(720, 520);
        setMinimumSize(new Dimension(640, 460));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));

        add(buildFormPanel(), BorderLayout.NORTH);
        add(buildTablePanel(), BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        refreshTable();
    }


    private JPanel buildFormPanel() {
        JPanel outer = new JPanel(new BorderLayout());
        outer.setBorder(new EmptyBorder(12, 12, 6, 12));

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0;
        form.add(new JLabel("Nombre:"), gbc);
        nameField = new JTextField(18);
        gbc.gridx = 1;
        form.add(nameField, gbc);

        gbc.gridx = 2;
        form.add(new JLabel("Telefono:"), gbc);
        phoneField = new JTextField(14);
        gbc.gridx = 3;
        form.add(phoneField, gbc);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        JButton createBtn = new JButton("Create");
        JButton readBtn   = new JButton("Read");
        JButton updateBtn = new JButton("Update");
        JButton deleteBtn = new JButton("Delete");
        JButton clearBtn  = new JButton("Limpiar");

        createBtn.addActionListener(e -> onCreate());
        readBtn.addActionListener(e -> onRead());
        updateBtn.addActionListener(e -> onUpdate());
        deleteBtn.addActionListener(e -> onDelete());
        clearBtn.addActionListener(e -> clearForm());

        buttons.add(createBtn);
        buttons.add(readBtn);
        buttons.add(updateBtn);
        buttons.add(deleteBtn);
        buttons.add(clearBtn);

        outer.add(form, BorderLayout.CENTER);
        outer.add(buttons, BorderLayout.SOUTH);
        outer.setBorder(BorderFactory.createTitledBorder("Datos del contacto"));
        return outer;
    }


    private JPanel buildTablePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(new EmptyBorder(0, 12, 0, 12));

        tableModel = new DefaultTableModel(new Object[]{"Nombre", "Telefono"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        table = new JTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0) {
                nameField.setText(String.valueOf(tableModel.getValueAt(row, 0)));
                phoneField.setText(String.valueOf(tableModel.getValueAt(row, 1)));
            }
        });

        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        panel.setBorder(BorderFactory.createTitledBorder("Contactos (contacts.txt)"));
        return panel;
    }

    private JLabel buildStatusBar() {
        statusLabel = new JLabel("Listo.");
        statusLabel.setBorder(new EmptyBorder(6, 12, 8, 12));
        return statusLabel;
    }



    private void onCreate() {
        String name = nameField.getText().trim();
        String phone = phoneField.getText().trim();
        if (name.isEmpty() || phone.isEmpty()) {
            status("Nombre y telefono son obligatorios.", true);
            return;
        }
        try {
            dao.create(new Contact(name, phone));
            status("Contacto \"" + name + "\" creado correctamente.", false);
            clearForm();
            refreshTable();
        } catch (IOException ex) {
            status("Error al crear: " + ex.getMessage(), true);
        }
    }

    private void onRead() {
        refreshTable();
        status("Lista actualizada desde contacts.txt (" + tableModel.getRowCount() + " registros).", false);
    }

    private void onUpdate() {
        int row = table.getSelectedRow();
        if (row < 0) {
            status("Selecciona en la tabla el contacto que deseas actualizar.", true);
            return;
        }
        String originalName = String.valueOf(tableModel.getValueAt(row, 0));
        String newName = nameField.getText().trim();
        String newPhone = phoneField.getText().trim();
        if (newName.isEmpty() || newPhone.isEmpty()) {
            status("Nombre y telefono son obligatorios.", true);
            return;
        }
        try {
            boolean ok = dao.update(originalName, new Contact(newName, newPhone));
            if (ok) {
                status("Contacto actualizado correctamente.", false);
                clearForm();
                refreshTable();
            } else {
                status("No se encontro el contacto original.", true);
            }
        } catch (IOException ex) {
            status("Error al actualizar: " + ex.getMessage(), true);
        }
    }

    private void onDelete() {
        int row = table.getSelectedRow();
        if (row < 0) {
            status("Selecciona en la tabla el contacto que deseas eliminar.", true);
            return;
        }
        String name = String.valueOf(tableModel.getValueAt(row, 0));
        int confirm = JOptionPane.showConfirmDialog(this,
                "¿Eliminar el contacto \"" + name + "\"?",
                "Confirmar eliminacion", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        try {
            boolean ok = dao.delete(name);
            status(ok ? "Contacto eliminado." : "No se encontro el contacto.", !ok);
            clearForm();
            refreshTable();
        } catch (IOException ex) {
            status("Error al eliminar: " + ex.getMessage(), true);
        }
    }

    private void clearForm() {
        nameField.setText("");
        phoneField.setText("");
        table.clearSelection();
    }

    private void refreshTable() {
        try {
            List<Contact> contacts = dao.readAll();
            tableModel.setRowCount(0);
            for (Contact c : contacts) {
                tableModel.addRow(new Object[]{c.getName(), c.getPhone()});
            }
        } catch (IOException ex) {
            status("Error al leer el archivo: " + ex.getMessage(), true);
        }
    }

    private void status(String msg, boolean isError) {
        statusLabel.setText(msg);
        statusLabel.setForeground(isError ? new Color(170, 0, 0) : new Color(0, 110, 0));
    }
}
