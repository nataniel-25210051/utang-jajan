import java.awt.*;
import java.sql.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class App {
    static Color krem = new Color(250, 244, 232);
    static Color coklat = new Color(74, 52, 38);
    static Color hijau = new Color(47, 107, 79);
    static Color merah = new Color(160, 60, 50);

    static Connection db;
    static java.util.List<Integer> daftarId = new java.util.ArrayList<>();
    static JFrame jendela = new JFrame("Utang Jajan");
    static JTextField nama = new JTextField();
    static JTextField jajanan = new JTextField();
    static JTextField jumlah = new JTextField();
    static JTextField cari = new JTextField(20);
    static JComboBox<String> status = new JComboBox<>(new String[]{"Belum Lunas", "Lunas"});
    static JLabel total = new JLabel();
    static DefaultTableModel model = new DefaultTableModel(
            new String[]{"No", "Nama", "Jajanan", "Jumlah (Rp)", "Status"}, 0) {
        public boolean isCellEditable(int baris, int kolom) {
            return false;
        }
    };
    static JTable tabel = new JTable(model);

    public static void main(String[] args) throws Exception {
        db = DriverManager.getConnection("jdbc:h2:./utang");
        db.createStatement().execute(
            "CREATE TABLE IF NOT EXISTS utang (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "nama VARCHAR(100), jajanan VARCHAR(100), " +
            "jumlah INT, status VARCHAR(20))");

        JLabel judul = new JLabel("Buku Utang Jajan");
        judul.setFont(new Font("Serif", Font.BOLD, 30));
        judul.setForeground(coklat);

        JPanel form = panel(new GridLayout(2, 4, 10, 5));
        form.add(new JLabel("Nama"));
        form.add(new JLabel("Jajanan"));
        form.add(new JLabel("Jumlah (Rp)"));
        form.add(new JLabel("Status"));
        form.add(nama);
        form.add(jajanan);
        form.add(jumlah);
        form.add(status);

        JPanel tombol = panel(new GridLayout(1, 4, 10, 0));
        tombol.add(buatTombol("Tambah", hijau, () -> tambah()));
        tombol.add(buatTombol("Simpan Edit", coklat, () -> edit()));
        tombol.add(buatTombol("Hapus", merah, () -> hapus()));
        tombol.add(buatTombol("Bersihkan", Color.GRAY, () -> bersihkan()));

        JPanel pencarian = panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        pencarian.add(new JLabel("Cari nama:  "));
        pencarian.add(cari);
        pencarian.add(Box.createHorizontalStrut(10));
        pencarian.add(buatTombol("Cari", coklat, () -> tampilkan()));

        JPanel atas = panel(new GridLayout(0, 1, 0, 8));
        atas.add(judul);
        atas.add(form);
        atas.add(tombol);
        atas.add(pencarian);

        tabel.setRowHeight(28);
        tabel.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabel.getSelectionModel().addListSelectionListener(e -> isiForm());

        total.setFont(new Font("Serif", Font.BOLD, 18));
        total.setForeground(merah);

        JPanel utama = panel(new BorderLayout(0, 12));
        utama.setBorder(BorderFactory.createEmptyBorder(20, 25, 20, 25));
        utama.add(atas, BorderLayout.NORTH);
        utama.add(new JScrollPane(tabel), BorderLayout.CENTER);
        utama.add(total, BorderLayout.SOUTH);

        tampilkan();
        jendela.add(utama);
        jendela.setSize(750, 600);
        jendela.setLocationRelativeTo(null);
        jendela.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        jendela.setVisible(true);
    }

    static JPanel panel(LayoutManager susunan) {
        JPanel p = new JPanel(susunan);
        p.setBackground(krem);
        return p;
    }

    static JButton buatTombol(String teks, Color warna, Runnable aksi) {
        JButton b = new JButton(teks);
        b.setBackground(warna);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.addActionListener(e -> aksi.run());
        return b;
    }

    // TAMPILKAN dan CARI data
    static void tampilkan() {
        try {
            PreparedStatement ps = db.prepareStatement(
                "SELECT * FROM utang WHERE LOWER(nama) LIKE LOWER(?) ORDER BY id");
            ps.setString(1, "%" + cari.getText().trim() + "%");
            ResultSet rs = ps.executeQuery();
            model.setRowCount(0);
            daftarId.clear();
            while (rs.next()) {
                daftarId.add(rs.getInt("id"));
                model.addRow(new Object[]{model.getRowCount() + 1, rs.getString("nama"),
                    rs.getString("jajanan"), rs.getInt("jumlah"), rs.getString("status")});
            }
            ResultSet jml = db.createStatement().executeQuery(
                "SELECT COALESCE(SUM(jumlah), 0) FROM utang WHERE status = 'Belum Lunas'");
            jml.next();
            total.setText("Total belum lunas: Rp " + jml.getLong(1));
        } catch (SQLException e) {
            pesan(e.getMessage());
        }
    }

    static void tambah() {
        jalankan("INSERT INTO utang (nama, jajanan, jumlah, status) VALUES (?, ?, ?, ?)", 0);
    }

    static void edit() {
        int id = idTerpilih();
        if (id > 0) {
            jalankan("UPDATE utang SET nama=?, jajanan=?, jumlah=?, status=? WHERE id=?", id);
        }
    }

    // dipakai bersama oleh tambah dan edit
    static void jalankan(String sql, int id) {
        if (nama.getText().isBlank() || jajanan.getText().isBlank()) {
            pesan("Nama dan jajanan harus diisi");
            return;
        }
        try {
            int angka = Integer.parseInt(jumlah.getText().trim());
            PreparedStatement ps = db.prepareStatement(sql);
            ps.setString(1, nama.getText().trim());
            ps.setString(2, jajanan.getText().trim());
            ps.setInt(3, angka);
            ps.setString(4, (String) status.getSelectedItem());
            if (id > 0) {
                ps.setInt(5, id);
            }
            ps.executeUpdate();
            bersihkan();
        } catch (NumberFormatException e) {
            pesan("Jumlah harus angka, contoh: 5000");
        } catch (SQLException e) {
            pesan(e.getMessage());
        }
    }

    static void hapus() {
        int id = idTerpilih();
        if (id == 0 || JOptionPane.showConfirmDialog(jendela, "Yakin hapus data ini?",
                "Hapus", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            PreparedStatement ps = db.prepareStatement("DELETE FROM utang WHERE id=?");
            ps.setInt(1, id);
            ps.executeUpdate();
            bersihkan();
        } catch (SQLException e) {
            pesan(e.getMessage());
        }
    }

    static int idTerpilih() {
        int baris = tabel.getSelectedRow();
        if (baris < 0) {
            pesan("Klik dulu data di tabel");
            return 0;
        }
        return daftarId.get(baris);
    }

    static void isiForm() {
        int baris = tabel.getSelectedRow();
        if (baris >= 0) {
            nama.setText(model.getValueAt(baris, 1).toString());
            jajanan.setText(model.getValueAt(baris, 2).toString());
            jumlah.setText(model.getValueAt(baris, 3).toString());
            status.setSelectedItem(model.getValueAt(baris, 4));
        }
    }

    static void bersihkan() {
        nama.setText("");
        jajanan.setText("");
        jumlah.setText("");
        cari.setText("");
        status.setSelectedIndex(0);
        tampilkan();
    }

    static void pesan(String teks) {
        JOptionPane.showMessageDialog(jendela, teks);
    }
}