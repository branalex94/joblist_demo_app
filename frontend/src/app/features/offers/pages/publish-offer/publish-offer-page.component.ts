import { Component, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { OffersApiService, OfferCategory, OfferRequest, OwnOffer, OfferType } from '../../../../core/offers/offers-api.service';
import { AccountApiService } from '../../../../core/auth/account-api.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { ButtonComponent } from '../../../../shared/ui/button/button.component';
import { CardComponent } from '../../../../shared/ui/card/card.component';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';
import { SALARY_RANGE_MESSAGE, salaryRangeValidator } from '../../validators/salary-range.validator';

/** Mensajes de la validación propia de cada campo del formulario. */
const FIELD_MESSAGES: Partial<Record<string, string>> = {
  type: 'Elige el tipo de oferta.',
  categoryId: 'Elige una categoría.',
  title: 'Escribe el cargo o título, hasta 120 caracteres.',
  description: 'Escribe la descripción, hasta 5000 caracteres.',
  responsibilities: 'Escribe las responsabilidades o servicios, hasta 10000 caracteres.',
  municipality: 'Escribe el municipio, hasta 80 caracteres.',
  contactEmail: 'Escribe un correo válido, de hasta 254 caracteres.',
};

@Component({
  selector: 'app-publish-offer-page', standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ButtonComponent, CardComponent, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './publish-offer-page.component.html',
  styleUrl: './publish-offer-page.component.css',
})
export class PublishOfferPageComponent implements OnInit {
  private readonly api = inject(OffersApiService);
  private readonly account = inject(AccountApiService);
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly route = inject(ActivatedRoute);
  readonly categories = signal<OfferCategory[]>([]);
  readonly ownOffers = signal<OwnOffer[]>([]);
  readonly loading = signal(true); readonly categoriesLoading = signal(true); readonly saving = signal(false); readonly editing = signal(false);
  readonly canPublishJobs = signal(false); readonly editingJob = signal(false); readonly companyRequired = signal(false);
  /** Error al cargar la pantalla (categorías, oferta en edición o «Tus ofertas»): se muestra arriba. */
  readonly loadError = signal<string | null>(null);
  /** Error general del envío y mensaje de éxito: se muestran junto al botón de envío. */
  readonly formError = signal<string | null>(null); readonly success = signal<string | null>(null);
  /** Errores del servidor por campo (`details`, y `SALARY_RANGE_INVALID` bajo la clave `salaryRange`): se muestran bajo el campo. */
  readonly fieldErrors = signal<Record<string, string>>({});
  readonly form = this.fb.group({ type: ['SERVICE' as OfferType, Validators.required], categoryId: ['', Validators.required], title: ['', [Validators.required, Validators.maxLength(120)]], description: ['', [Validators.required, Validators.maxLength(5000)]], responsibilities: ['', [Validators.required, Validators.maxLength(10000)]], municipality: ['', [Validators.required, Validators.maxLength(80)]], salaryMin: [''], salaryMax: [''], address: [''], contactEmail: ['', [Validators.email, Validators.maxLength(254)]] }, { validators: salaryRangeValidator() });
  readonly confirmingCloseId = signal<number | null>(null);
  readonly closingId = signal<number | null>(null);
  readonly closeError = signal<{ offerId: number; message: string } | null>(null);
  private editId: number | null = null;

  constructor() {
    // El error del servidor de un campo deja de valer en cuanto la persona cambia ese campo.
    for (const name of Object.keys(this.form.controls)) {
      this.form.get(name)!.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
        this.clearFieldError(name);
        if (name === 'salaryMin' || name === 'salaryMax') this.clearFieldError('salaryRange');
      });
    }
  }

  /** Mensaje bajo un campo: el de su validación propia si fue tocado y es inválido, o el que devolvió el servidor. */
  fieldError(name: string): string | null {
    const control = this.form.get(name);
    if (control?.invalid && control.touched) return FIELD_MESSAGES[name] ?? null;
    return this.fieldErrors()[name] ?? null;
  }

  /** Mensaje del rango salarial inválido, visible cuando la persona ya tocó o modificó alguno de los dos salarios. */
  salaryRangeMessage(): string | null {
    const { salaryMin, salaryMax } = this.form.controls;
    const interacted = salaryMin.touched || salaryMin.dirty || salaryMax.touched || salaryMax.dirty;
    if (this.form.hasError('salaryRange') && interacted) return SALARY_RANGE_MESSAGE;
    return this.fieldErrors()['salaryRange'] ?? null;
  }

  ngOnInit(): void {
    this.account.getProfile().subscribe({ next: (profile) => { const employer = profile.roles.includes('EMPLOYER'); this.canPublishJobs.set(employer); if (employer && !this.editing()) this.form.patchValue({ type: 'JOB' }); } });
    this.api.categories().pipe(finalize(() => this.categoriesLoading.set(false))).subscribe({
      next: (items) => this.categories.set(items),
      error: (failure: unknown) => this.loadError.set(failure instanceof ApiFailure ? failure.message : 'No se pudieron cargar las categorías.'),
    });
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.editId = Number.isInteger(id) && id > 0 ? id : null;
    this.editing.set(this.editId !== null);
    if (this.editId !== null) this.loadOffer(this.editId); else { this.loading.set(false); this.loadOwnOffers(); }
  }
  save(): void {
    this.formError.set(null); this.fieldErrors.set({}); this.success.set(null); this.companyRequired.set(false);
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.saving.set(true);
    const raw = this.form.getRawValue();
    const payload: OfferRequest = { ...raw, categoryId: Number(raw.categoryId), salaryMin: raw.salaryMin === '' ? null : Number(raw.salaryMin), salaryMax: raw.salaryMax === '' ? null : Number(raw.salaryMax), address: raw.address.trim() || null, contactEmail: raw.type === 'JOB' ? raw.contactEmail.trim() || null : null };
    const request = this.editId === null ? this.api.create(payload) : this.api.update(this.editId, payload);
    request.pipe(finalize(() => this.saving.set(false))).subscribe({ next: (offer) => { this.success.set(`La oferta quedó en estado ${this.statusLabel(offer)}.`); this.ownOffers.update((items) => [offer, ...items.filter((item) => item.id !== offer.id)]); if (this.editId === null) this.form.reset({ type: this.canPublishJobs() ? 'JOB' : 'SERVICE', categoryId: '', title: '', description: '', responsibilities: '', municipality: '', salaryMin: '', salaryMax: '', address: '', contactEmail: '' }); }, error: (failure: unknown) => this.showSaveError(failure) });
  }
  /** Solo se rotula `CLOSED`; el resto de estados se traducirá en `localize-domain-labels`. */
  offerStatusLabel(status: OwnOffer['status']): string { return status === 'CLOSED' ? 'Vacante cerrada' : status; }
  askToClose(offerId: number): void { this.closeError.set(null); this.confirmingCloseId.set(offerId); }
  cancelClose(): void { if (this.closingId() === null) this.confirmingCloseId.set(null); }
  confirmClose(offerId: number): void {
    if (this.closingId() !== null) return;
    this.closeError.set(null);
    this.closingId.set(offerId);
    this.api.close(offerId).subscribe({
      next: (closed) => { this.ownOffers.update((items) => items.map((item) => item.id === closed.id ? closed : item)); this.confirmingCloseId.set(null); this.closingId.set(null); },
      error: (failure: unknown) => { this.closeError.set({ offerId, message: failure instanceof ApiFailure ? failure.message : 'No fue posible cerrar la oferta.' }); this.confirmingCloseId.set(null); this.closingId.set(null); },
    });
  }
  private loadOwnOffers(): void {
    this.api.mine().subscribe({ next: (offers) => this.ownOffers.set(offers), error: (failure: unknown) => this.loadError.set(failure instanceof ApiFailure ? failure.message : 'No se pudieron cargar tus ofertas.') });
  }
  private loadOffer(id: number): void {
    this.api.mine().pipe(finalize(() => this.loading.set(false))).subscribe({ next: (offers) => { const offer = offers.find((item) => item.id === id); if (!offer) { this.loadError.set('No se encontró una oferta propia con ese identificador.'); return; } this.editingJob.set(offer.type === 'JOB'); this.form.patchValue({ type: offer.type, categoryId: String(offer.categoryId), title: offer.title, description: offer.description, responsibilities: offer.responsibilities, municipality: offer.municipality, salaryMin: offer.salaryMin === null ? '' : String(offer.salaryMin), salaryMax: offer.salaryMax === null ? '' : String(offer.salaryMax), address: offer.address ?? '', contactEmail: offer.contactEmail ?? '' }); this.form.markAllAsTouched(); }, error: (failure: unknown) => this.loadError.set(failure instanceof ApiFailure ? failure.message : 'No se pudo cargar la oferta.') });
  }
  /**
   * Reparte el error de un envío: los `details` de campos del formulario y `SALARY_RANGE_INVALID` van bajo su campo;
   * el resto (otros `code`, detalles de campos ajenos o fallos de red) es el error general, junto al botón.
   */
  private showSaveError(failure: unknown): void {
    if (!(failure instanceof ApiFailure)) { this.formError.set('No fue posible guardar la oferta.'); return; }
    if (failure.code === 'VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB') this.companyRequired.set(true);
    if (failure.code === 'SALARY_RANGE_INVALID') { this.fieldErrors.set({ salaryRange: failure.message }); return; }
    const byField: Record<string, string> = {};
    let unassigned = failure.details.length === 0;
    for (const detail of failure.details) {
      if (detail.field in this.form.controls) byField[detail.field] ??= detail.message; else unassigned = true;
    }
    this.fieldErrors.set(byField);
    if (unassigned) this.formError.set(failure.message);
  }
  private clearFieldError(name: string): void {
    if (!(name in this.fieldErrors())) return;
    this.fieldErrors.update(({ [name]: _removed, ...rest }) => rest);
  }
  private statusLabel(offer: OwnOffer): string { return offer.status === 'PENDING_REVIEW' ? 'pendiente de revisión' : offer.status.toLowerCase(); }
}
