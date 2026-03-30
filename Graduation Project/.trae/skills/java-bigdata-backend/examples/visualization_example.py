"""
Apache Superset Integration Example
Demonstrates how to create visualizations with Superset and ECharts
"""

import pandas as pd
import numpy as np
from datetime import datetime, timedelta
import json

# Generate sample data
def generate_sample_data():
    """Generate sample metrics data for visualization"""
    np.random.seed(42)
    
    # Generate time series data
    dates = pd.date_range(start='2024-01-01', end='2024-01-31', freq='H')
    n_records = len(dates)
    
    data = {
        'timestamp': dates,
        'user_id': np.random.choice(['user1', 'user2', 'user3', 'user4', 'user5'], n_records),
        'event_type': np.random.choice(['click', 'purchase', 'view', 'signup'], n_records),
        'value': np.random.exponential(scale=50, size=n_records),
        'region': np.random.choice(['US', 'EU', 'APAC'], n_records),
        'device': np.random.choice(['mobile', 'desktop', 'tablet'], n_records)
    }
    
    df = pd.DataFrame(data)
    df['date'] = df['timestamp'].dt.date
    df['hour'] = df['timestamp'].dt.hour
    df['day_of_week'] = df['timestamp'].dt.dayofweek
    
    return df


# ECharts visualization functions
def create_throughput_chart(df):
    """Create ECharts line chart for throughput over time"""
    
    # Aggregate by hour
    hourly_data = df.groupby('hour').agg({
        'value': ['count', 'sum', 'mean']
    }).reset_index()
    hourly_data.columns = ['hour', 'event_count', 'total_value', 'avg_value']
    
    # ECharts configuration
    chart_config = {
        'title': {
            'text': 'Throughput Analysis by Hour',
            'left': 'center'
        },
        'tooltip': {
            'trigger': 'axis'
        },
        'legend': {
            'data': ['Event Count', 'Total Value', 'Average Value'],
            'top': '10%'
        },
        'xAxis': {
            'type': 'category',
            'data': hourly_data['hour'].tolist(),
            'name': 'Hour of Day'
        },
        'yAxis': [
            {
                'type': 'value',
                'name': 'Count',
                'position': 'left'
            },
            {
                'type': 'value',
                'name': 'Value',
                'position': 'right'
            }
        ],
        'series': [
            {
                'name': 'Event Count',
                'type': 'line',
                'data': hourly_data['event_count'].tolist(),
                'yAxisIndex': 0,
                'smooth': True
            },
            {
                'name': 'Total Value',
                'type': 'line',
                'data': hourly_data['total_value'].tolist(),
                'yAxisIndex': 1,
                'smooth': True
            },
            {
                'name': 'Average Value',
                'type': 'line',
                'data': hourly_data['avg_value'].tolist(),
                'yAxisIndex': 1,
                'smooth': True
            }
        ]
    }
    
    return chart_config


def create_event_type_distribution(df):
    """Create ECharts pie chart for event type distribution"""
    
    event_counts = df['event_type'].value_counts()
    
    chart_config = {
        'title': {
            'text': 'Event Type Distribution',
            'left': 'center'
        },
        'tooltip': {
            'trigger': 'item',
            'formatter': '{a} <br/>{b}: {c} ({d}%)'
        },
        'legend': {
            'orient': 'vertical',
            'left': 'left',
            'data': event_counts.index.tolist()
        },
        'series': [
            {
                'name': 'Event Types',
                'type': 'pie',
                'radius': '50%',
                'data': [
                    {'name': event_type, 'value': count}
                    for event_type, count in event_counts.items()
                ],
                'emphasis': {
                    'itemStyle': {
                        'shadowBlur': 10,
                        'shadowOffsetX': 0,
                        'shadowColor': 'rgba(0, 0, 0, 0.5)'
                    }
                }
            }
        ]
    }
    
    return chart_config


def create_region_heatmap(df):
    """Create ECharts heatmap for regional activity"""
    
    # Create pivot table
    heatmap_data = df.pivot_table(
        values='value',
        index='region',
        columns='day_of_week',
        aggfunc='sum',
        fill_value=0
    )
    
    days = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']
    
    chart_config = {
        'title': {
            'text': 'Regional Activity Heatmap',
            'left': 'center'
        },
        'tooltip': {
            'position': 'top',
            'formatter': '{b}: {c}'
        },
        'grid': {
            'height': '70%',
            'top': '10%'
        },
        'xAxis': {
            'type': 'category',
            'data': days,
            'splitArea': {
                'show': True
            }
        },
        'yAxis': {
            'type': 'category',
            'data': heatmap_data.index.tolist(),
            'splitArea': {
                'show': True
            }
        },
        'visualMap': {
            'min': 0,
            'max': heatmap_data.values.max(),
            'calculable': True,
            'orient': 'horizontal',
            'left': 'center',
            'bottom': '15%'
        },
        'series': [
            {
                'name': 'Activity',
                'type': 'heatmap',
                'data': [
                    [j, i, heatmap_data.values[i][j]]
                    for i in range(len(heatmap_data.index))
                    for j in range(len(days))
                ],
                'label': {
                    'show': True
                },
                'emphasis': {
                    'itemStyle': {
                        'shadowBlur': 10,
                        'shadowColor': 'rgba(0, 0, 0, 0.5)'
                    }
                }
            }
        ]
    }
    
    return chart_config


def create_latency_distribution(df):
    """Create ECharts histogram for latency/value distribution"""
    
    # Create bins
    bins = [0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, float('inf')]
    labels = ['0-10', '10-20', '20-30', '30-40', '40-50', 
              '50-60', '60-70', '70-80', '80-90', '90-100', '100+']
    
    df['value_range'] = pd.cut(df['value'], bins=bins, labels=labels)
    distribution = df['value_range'].value_counts().sort_index()
    
    chart_config = {
        'title': {
            'text': 'Value Distribution',
            'left': 'center'
        },
        'tooltip': {
            'trigger': 'axis',
            'axisPointer': {
                'type': 'shadow'
            }
        },
        'xAxis': {
            'type': 'category',
            'data': distribution.index.tolist(),
            'name': 'Value Range'
        },
        'yAxis': {
            'type': 'value',
            'name': 'Count'
        },
        'series': [
            {
                'name': 'Count',
                'type': 'bar',
                'data': distribution.values.tolist(),
                'itemStyle': {
                    'color': {
                        'type': 'linear',
                        'x': 0,
                        'y': 0,
                        'x2': 0,
                        'y2': 1,
                        'colorStops': [
                            {'offset': 0, 'color': '#83bff6'},
                            {'offset': 0.5, 'color': '#188df0'},
                            {'offset': 1, 'color': '#188df0'}
                        ]
                    }
                }
            }
        ]
    }
    
    return chart_config


def create_dashboard(df):
    """Create a complete dashboard with multiple charts"""
    
    dashboard = {
        'charts': {
            'throughput': create_throughput_chart(df),
            'event_distribution': create_event_type_distribution(df),
            'regional_heatmap': create_region_heatmap(df),
            'value_distribution': create_latency_distribution(df)
        },
        'summary_stats': {
            'total_events': len(df),
            'unique_users': df['user_id'].nunique(),
            'total_value': df['value'].sum(),
            'avg_value': df['value'].mean(),
            'date_range': {
                'start': df['date'].min().isoformat(),
                'end': df['date'].max().isoformat()
            }
        }
    }
    
    return dashboard


# Superset integration
def create_superset_dashboard_config(df):
    """
    Create configuration for Apache Superset dashboard
    This can be used to programmatically create dashboards in Superset
    """
    
    config = {
        'dashboard_title': 'Big Data Metrics Dashboard',
        'charts': [
            {
                'chart_type': 'line',
                'name': 'Throughput Over Time',
                'datasource': 'events',
                'viz_type': 'echarts_timeseries_line',
                'metrics': ['count', 'sum(value)', 'avg(value)'],
                'time_column': 'timestamp',
                'granularity': 'hour'
            },
            {
                'chart_type': 'pie',
                'name': 'Event Type Distribution',
                'datasource': 'events',
                'viz_type': 'pie',
                'metrics': ['count'],
                'groupby': ['event_type']
            },
            {
                'chart_type': 'dist_bar',
                'name': 'Regional Activity',
                'datasource': 'events',
                'viz_type': 'dist_bar',
                'metrics': ['sum(value)'],
                'groupby': ['region', 'day_of_week']
            },
            {
                'chart_type': 'histogram',
                'name': 'Value Distribution',
                'datasource': 'events',
                'viz_type': 'histogram',
                'metrics': ['count'],
                'groupby': ['value']
            }
        ],
        'filters': [
            {
                'column': 'date',
                'type': 'date_range'
            },
            {
                'column': 'region',
                'type': 'multi_select'
            },
            {
                'column': 'event_type',
                'type': 'multi_select'
            }
        ]
    }
    
    return config


def export_to_html(dashboard, output_file='dashboard.html'):
    """Export dashboard to HTML file with ECharts"""
    
    html_template = """
<!DOCTYPE html>
<html>
<head>
    <meta charset="utf-8">
    <title>Big Data Metrics Dashboard</title>
    <script src="https://cdn.jsdelivr.net/npm/echarts@5.4.3/dist/echarts.min.js"></script>
    <style>
        body {{
            font-family: Arial, sans-serif;
            margin: 20px;
            background-color: #f5f5f5;
        }}
        .container {{
            max-width: 1400px;
            margin: 0 auto;
        }}
        .header {{
            background-color: #1890ff;
            color: white;
            padding: 20px;
            border-radius: 8px;
            margin-bottom: 20px;
        }}
        .stats {{
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
            gap: 20px;
            margin-bottom: 20px;
        }}
        .stat-card {{
            background: white;
            padding: 20px;
            border-radius: 8px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
        }}
        .stat-label {{
            color: #666;
            font-size: 14px;
            margin-bottom: 5px;
        }}
        .stat-value {{
            color: #1890ff;
            font-size: 24px;
            font-weight: bold;
        }}
        .charts-grid {{
            display: grid;
            grid-template-columns: repeat(2, 1fr);
            gap: 20px;
        }}
        .chart-container {{
            background: white;
            padding: 20px;
            border-radius: 8px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
        }}
        .chart {{
            width: 100%;
            height: 400px;
        }}
    </style>
</head>
<body>
    <div class="container">
        <div class="header">
            <h1>Big Data Metrics Dashboard</h1>
            <p>Real-time analytics and visualization</p>
        </div>
        
        <div class="stats">
            <div class="stat-card">
                <div class="stat-label">Total Events</div>
                <div class="stat-value">{total_events:,}</div>
            </div>
            <div class="stat-card">
                <div class="stat-label">Unique Users</div>
                <div class="stat-value">{unique_users:,}</div>
            </div>
            <div class="stat-card">
                <div class="stat-label">Total Value</div>
                <div class="stat-value">${total_value:,.2f}</div>
            </div>
            <div class="stat-card">
                <div class="stat-label">Average Value</div>
                <div class="stat-value">${avg_value:.2f}</div>
            </div>
        </div>
        
        <div class="charts-grid">
            <div class="chart-container">
                <div id="throughput" class="chart"></div>
            </div>
            <div class="chart-container">
                <div id="event_distribution" class="chart"></div>
            </div>
            <div class="chart-container">
                <div id="regional_heatmap" class="chart"></div>
            </div>
            <div class="chart-container">
                <div id="value_distribution" class="chart"></div>
            </div>
        </div>
    </div>
    
    <script>
        // Initialize charts
        var throughputChart = echarts.init(document.getElementById('throughput'));
        var eventDistChart = echarts.init(document.getElementById('event_distribution'));
        var heatmapChart = echarts.init(document.getElementById('regional_heatmap'));
        var valueDistChart = echarts.init(document.getElementById('value_distribution'));
        
        // Set chart options
        throughputChart.setOption({throughput_config});
        eventDistChart.setOption({event_dist_config});
        heatmapChart.setOption({heatmap_config});
        valueDistChart.setOption({value_dist_config});
        
        // Responsive resize
        window.addEventListener('resize', function() {{
            throughputChart.resize();
            eventDistChart.resize();
            heatmapChart.resize();
            valueDistChart.resize();
        }});
    </script>
</body>
</html>
    """
    
    # Format stats
    stats = dashboard['summary_stats']
    charts = dashboard['charts']
    
    html = html_template.format(
        total_events=stats['total_events'],
        unique_users=stats['unique_users'],
        total_value=stats['total_value'],
        avg_value=stats['avg_value'],
        throughput_config=json.dumps(charts['throughput']),
        event_dist_config=json.dumps(charts['event_distribution']),
        heatmap_config=json.dumps(charts['regional_heatmap']),
        value_dist_config=json.dumps(charts['value_distribution'])
    )
    
    with open(output_file, 'w', encoding='utf-8') as f:
        f.write(html)
    
    print(f"Dashboard exported to {output_file}")


# Main execution
if __name__ == "__main__":
    # Generate sample data
    df = generate_sample_data()
    
    # Create dashboard
    dashboard = create_dashboard(df)
    
    # Export to HTML
    export_to_html(dashboard, 'dashboard.html')
    
    # Create Superset configuration
    superset_config = create_superset_dashboard_config(df)
    
    # Save Superset config
    with open('superset_config.json', 'w') as f:
        json.dump(superset_config, f, indent=2)
    
    print("Visualization examples created successfully!")
    print("- dashboard.html: Interactive dashboard with ECharts")
    print("- superset_config.json: Configuration for Apache Superset")
