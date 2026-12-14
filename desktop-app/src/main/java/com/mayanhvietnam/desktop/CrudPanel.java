package com.mayanhvietnam.desktop;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.TableRowSorter;

/**
 * Khung chung cho các màn hình danh sách đơn giản có Thêm / Sửa / Xóa
 * (danh mục, thương hiệu, chi nhánh). Lớp con chỉ cần khai báo cột, cách tải, lưu và xóa.
 */
abstract class CrudPanel<T> extends FeaturePanel {
    protected final Ui.ListTableModel<T> model;
    protected final JTable table;
    private final TableRowSorter<Ui.ListTableModel<T>> sorter;
    private final String entityName;

    CrudPanel(AppContext ctx, String title, String description, String entityName, List<Ui.Column<T>> columns, boolean allowCreateDelete) {
        this(ctx, title, description, entityName, columns, true, allowCreateDelete);
    }

    CrudPanel(AppContext ctx, String title, String description, String entityName, List<Ui.Column<T>> columns, boolean allowEdit, boolean allowCreateDelete) {
        super(ctx, title, description);
        this.entityName = entityName;
        model = new Ui.ListTableModel<>(columns);
        table = new JTable(model);
        sorter = new TableRowSorter<>(model);

        if (allowCreateDelete) {
            JButton add = Ui.primary("+  Thêm " + entityName);
            add.addActionListener(event -> edit(null));
            addHeaderAction(add);
        }
        JPanel listPanel = Ui.card();
        JPanel toolbar = new JPanel(new BorderLayout(12, 0));
        toolbar.setOpaque(false);
        JTextField search = searchField("Tìm kiếm " + entityName);
        toolbar.add(search, BorderLayout.WEST);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton refresh = button("Làm mới");
        JButton export = button("Xuất CSV");
        actions.add(refresh);
        if (allowEdit) {
            JButton editButton = button("Sửa");
            editButton.addActionListener(event -> {
                T item = selected();
                if (item == null) { ctx.warn("Chọn " + entityName + " cần sửa trước."); return; }
                edit(item);
            });
            actions.add(editButton);
        }
        if (allowCreateDelete) {
            JButton delete = button("Xóa");
            delete.addActionListener(event -> {
                T item = selected();
                if (item == null) { ctx.warn("Chọn " + entityName + " cần xóa trước."); return; }
                if (!confirm("Xóa " + entityName + " \"" + displayName(item) + "\" khỏi database?")) return;
                ctx.runAsync("Đang xóa " + entityName, () -> { delete(item); return null; }, ignored -> afterChange());
            });
            actions.add(delete);
        }
        actions.add(export);
        toolbar.add(actions, BorderLayout.EAST);
        listPanel.add(toolbar, BorderLayout.NORTH);
        Ui.styleTable(table);
        table.setRowSorter(sorter);
        listPanel.add(new JScrollPane(table), BorderLayout.CENTER);
        add(listPanel, BorderLayout.CENTER);

        bindSearch(search, sorter, null);
        refresh.addActionListener(event -> reload());
        export.addActionListener(event -> Ui.exportCsv(this, table, Ui.slugify(entityName)));
        if (allowEdit) onDoubleClick(table, () -> {
            T item = selected();
            if (item != null) edit(item);
        });
    }

    /** Đọc danh sách từ database. */
    protected abstract List<T> load() throws Exception;

    /** Ghi một bản ghi (thêm mới nếu id = 0, ngược lại cập nhật). */
    protected abstract void save(T item) throws Exception;

    protected void delete(T item) throws Exception {
        throw new UnsupportedOperationException();
    }

    /** Mở hộp thoại nhập liệu; trả về bản ghi đã chỉnh sửa hoặc null nếu người dùng hủy. */
    protected abstract T openEditor(T existing);

    protected abstract String displayName(T item);

    @Override
    void reload() {
        ctx.runAsync("Đang tải " + entityName, this::load, rows -> {
            model.setRows(rows);
            ctx.setStatus(rows.size() + " " + entityName + "  ·  Cập nhật từ database");
        });
    }

    private void edit(T existing) {
        T edited = openEditor(existing);
        if (edited == null) return;
        ctx.runAsync("Đang lưu " + entityName, () -> { save(edited); return null; }, ignored -> afterChange());
    }

    private void afterChange() {
        ctx.dataChanged();
        reload();
    }

    protected T selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.get(table.convertRowIndexToModel(row));
    }
}
