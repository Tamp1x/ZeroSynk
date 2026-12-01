using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;

namespace ZeroSynk.UI.Pages;

/// <summary>Clickable settings category row (icon + label + chevron) for the settings home list.</summary>
public partial class CategoryRow : System.Windows.Controls.UserControl
{
    public static readonly DependencyProperty IconProperty =
        DependencyProperty.Register(nameof(Icon), typeof(string), typeof(CategoryRow),
            new PropertyMetadata("", (d, e) => ((CategoryRow)d).IconText.Text = (string)e.NewValue ?? ""));

    public static readonly DependencyProperty HeaderProperty =
        DependencyProperty.Register(nameof(Header), typeof(string), typeof(CategoryRow),
            new PropertyMetadata("", (d, e) => ((CategoryRow)d).HeaderText.Text = (string)e.NewValue ?? ""));

    public static readonly DependencyProperty SubProperty =
        DependencyProperty.Register(nameof(Sub), typeof(string), typeof(CategoryRow),
            new PropertyMetadata("", (d, e) => ((CategoryRow)d).SubText.Text = (string)e.NewValue ?? ""));

    public string Icon
    {
        get => (string)GetValue(IconProperty);
        set => SetValue(IconProperty, value);
    }

    public string Header
    {
        get => (string)GetValue(HeaderProperty);
        set => SetValue(HeaderProperty, value);
    }

    public string Sub
    {
        get => (string)GetValue(SubProperty);
        set => SetValue(SubProperty, value);
    }

    public event RoutedEventHandler? Clicked;

    public CategoryRow()
    {
        InitializeComponent();
        IconText.Text = Icon;
        HeaderText.Text = Header;
        SubText.Text = Sub;
    }

    private void OnClick(object sender, MouseButtonEventArgs e)
    {
        Clicked?.Invoke(this, new RoutedEventArgs());
    }

    private void OnMouseEnter(object sender, System.Windows.Input.MouseEventArgs e) =>
        Root.SetResourceReference(Grid.BackgroundProperty, "HoverBrush");

    private void OnMouseLeave(object sender, System.Windows.Input.MouseEventArgs e) =>
        Root.Background = System.Windows.Media.Brushes.Transparent;
}
