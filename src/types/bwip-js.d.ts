declare module 'bwip-js' {
  export interface RenderOptions {
    bcid: string;
    text: string;
    scale?: number;
    height?: number;
    includetext?: boolean;
    textxalign?: string;
    backgroundcolor?: string;
    barcolor?: string;
    [key: string]: unknown;
  }
  const bwipjs: {
    toCanvas: (canvas: HTMLCanvasElement | string, opts: RenderOptions) => HTMLCanvasElement;
    toSVG?: (opts: RenderOptions) => string;
  };
  export default bwipjs;
}
