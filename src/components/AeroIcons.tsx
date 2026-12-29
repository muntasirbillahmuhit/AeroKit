import React from 'react';
import {
  Activity,
  AlignLeft,
  ArrowLeftRight,
  BatteryCharging,
  Box,
  Calculator,
  Calendar,
  CalendarClock,
  CheckSquare,
  Clock,
  CloudSun,
  Compass,
  Cpu,
  Crop,
  FileCheck,
  FilePlus2,
  FileText,
  Flashlight,
  Gauge,
  Globe,
  HardDrive,
  Hash,
  Hourglass,
  Image as ImageIcon,
  KeyRound,
  Layers,
  Lock,
  Magnet,
  Maximize2,
  Mic,
  Mountain,
  Percent,
  Pipette,
  QrCode,
  Radio,
  RotateCw,
  ScanLine,
  Scissors,
  SearchCode,
  SlidersHorizontal,
  Sparkles,
  StickyNote,
  Sun,
  Thermometer,
  Timer,
  Trash2,
  Type,
  Vibrate,
  Wifi,
  Wrench,
  Braces,
  Binary,
  Coins,
  Sigma,
  FileSpreadsheet,
} from 'lucide-react';
import {
  CATEGORY_CALCULATOR,
  CATEGORY_CONVERTER,
  CATEGORY_DEVELOPER,
  CATEGORY_IMAGE,
  CATEGORY_NETWORK,
  CATEGORY_PDF,
  CATEGORY_PRODUCTIVITY,
  CATEGORY_SENSORS,
  CATEGORY_SYSTEM,
  CATEGORY_TEXT,
} from '../data/toolRegistry';

export function getCategoryIcon(categoryId: string, className = 'w-4 h-4') {
  switch (categoryId) {
    case CATEGORY_CALCULATOR: return <Calculator className={className} strokeWidth={1.75} />;
    case CATEGORY_CONVERTER: return <ArrowLeftRight className={className} strokeWidth={1.75} />;
    case CATEGORY_TEXT: return <AlignLeft className={className} strokeWidth={1.75} />;
    case CATEGORY_IMAGE: return <ImageIcon className={className} strokeWidth={1.75} />;
    case CATEGORY_PDF: return <FileText className={className} strokeWidth={1.75} />;
    case CATEGORY_NETWORK: return <Wifi className={className} strokeWidth={1.75} />;
    case CATEGORY_PRODUCTIVITY: return <Clock className={className} strokeWidth={1.75} />;
    case CATEGORY_SENSORS: return <Compass className={className} strokeWidth={1.75} />;
    case CATEGORY_DEVELOPER: return <Braces className={className} strokeWidth={1.75} />;
    case CATEGORY_SYSTEM: return <Cpu className={className} strokeWidth={1.75} />;
    default: return <Box className={className} strokeWidth={1.75} />;
  }
}

export function getToolIcon(toolId: string, className = 'w-[19px] h-[19px]') {
  const props = { className, strokeWidth: 1.75 };
  switch (toolId) {
    case 'basic_calculator': return <Calculator {...props} />;
    case 'scientific_calculator': return <Sigma {...props} />;
    case 'percentage_calculator': return <Percent {...props} />;
    case 'age_calculator': return <CalendarClock {...props} />;

    case 'length_converter': return <ArrowLeftRight {...props} />;
    case 'weight_converter': return <SlidersHorizontal {...props} />;
    case 'temperature_converter': return <Thermometer {...props} />;
    case 'currency_converter': return <Coins {...props} />;

    case 'word_counter': return <AlignLeft {...props} />;
    case 'case_converter': return <Type {...props} />;
    case 'text_cleaner': return <FileSpreadsheet {...props} />;
    case 'quick_notes': return <StickyNote {...props} />;

    case 'image_compressor': return <Layers {...props} />;
    case 'image_resizer': return <Maximize2 {...props} />;
    case 'image_cropper': return <Crop {...props} />;
    case 'color_picker': return <Pipette {...props} />;

    case 'merge_pdf': return <FilePlus2 {...props} />;
    case 'split_pdf': return <Scissors {...props} />;
    case 'images_to_pdf': return <FileText {...props} />;
    case 'rotate_pdf': return <RotateCw {...props} />;

    case 'wifi_analyzer': return <Wifi {...props} />;
    case 'speed_test': return <Gauge {...props} />;
    case 'ping_test': return <Activity {...props} />;
    case 'dns_lookup': return <SearchCode {...props} />;
    case 'ip_info': return <Globe {...props} />;
    case 'network_report': return <FileCheck {...props} />;

    case 'clock': return <Clock {...props} />;
    case 'weather': return <CloudSun {...props} />;
    case 'stopwatch': return <Timer {...props} />;
    case 'countdown_timer': return <Hourglass {...props} />;
    case 'pomodoro_timer': return <Sparkles {...props} />;
    case 'calendar': return <Calendar {...props} />;
    case 'daily_tasks': return <CheckSquare {...props} />;

    case 'compass': return <Compass {...props} />;
    case 'bubble_level': return <SlidersHorizontal {...props} />;
    case 'sound_meter': return <Mic {...props} />;
    case 'light_meter': return <Sun {...props} />;
    case 'magnetometer': return <Magnet {...props} />;
    case 'altimeter': return <Mountain {...props} />;
    case 'flashlight': return <Flashlight {...props} />;

    case 'json_formatter': return <Braces {...props} />;
    case 'qr_generator': return <QrCode {...props} />;
    case 'qr_scanner': return <ScanLine {...props} />;
    case 'password_generator': return <KeyRound {...props} />;
    case 'uuid_generator': return <Hash {...props} />;
    case 'timestamp_converter': return <CalendarClock {...props} />;
    case 'base64_encoder': return <Binary {...props} />;
    case 'haptic_tester': return <Vibrate {...props} />;

    case 'device_info': return <Cpu {...props} />;
    case 'battery_monitor': return <BatteryCharging {...props} />;
    case 'storage_analyzer': return <HardDrive {...props} />;
    case 'clear_cache': return <Trash2 {...props} />;
    case 'sensor_tester': return <Radio {...props} />;
    default: return <Wrench {...props} />;
  }
}

export function AeroToolIconBox({
  toolId,
  selected = false,
  size = 'md',
}: {
  toolId: string;
  selected?: boolean;
  size?: 'sm' | 'md' | 'lg';
}) {
  const dims =
    size === 'sm' ? 'w-7 h-7 rounded-lg' : size === 'lg' ? 'w-11 h-11 rounded-xl' : 'w-9.5 h-9.5 rounded-[11px]';
  const iconDims = size === 'sm' ? 'w-3.5 h-3.5' : size === 'lg' ? 'w-5 h-5' : 'w-[19px] h-[19px]';
  return (
    <div
      className={`${dims} flex shrink-0 items-center justify-center border transition-colors ${
        selected
          ? 'border-aero-accent/40 bg-aero-accent/10 text-aero-accent'
          : 'border-aero-divider bg-aero-surface-2 text-aero-ink'
      }`}
    >
      {getToolIcon(toolId, iconDims)}
    </div>
  );
}
